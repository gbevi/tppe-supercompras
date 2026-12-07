package supercompras;

import java.math.BigDecimal;
import java.util.*;
import java.util.logging.Logger;

/**
 * Compras coletivas de supermercado.
 * (código legado: funciona "na maioria dos casos")
 */
public class SistemaCompras {
    private final List<Mercado> mercados;
    private final PedidoRepositorio repo;
    private final Map<String, ListaDeCompras> listas = new LinkedHashMap<>();

    private static final Logger LOGGER = Logger.getLogger(SistemaCompras.class.getName());

    private static final double LIMITE_INICIAL_TOTAL_COTACAO = 999999999;

    private static final String SEGUNDA_LISTA = "lista de compras rejeitada: o comprador já enviou uma lista nesta rodada";

    public SistemaCompras(List<Mercado> mercados, PedidoRepositorio repo) {
        this.mercados = mercados;
        this.repo = repo;
    }

    /**
     * Recebe a lista de um comprador. Este {@code catch} é o ponto único de log da rejeição: as
     * validações chamadas aqui (a do comprador pela RN-01, a da segunda lista e a da lista) só
     * lançam {@link EntradaInvalidaException} com mensagem genérica e não registram nada, para que
     * cada rejeição gere exatamente um WARNING.
     */
    public void receberLista(String compradorId, Map<String, Integer> itens) {
        try {
            listas.put(compradorId, novaListaDaRodada(compradorId, itens));
        } catch (EntradaInvalidaException rejeicao) {
            registrarRejeicao(rejeicao);
            throw rejeicao;
        }
    }

    private static void registrarRejeicao(EntradaInvalidaException rejeicao) {
        LOGGER.warning(rejeicao.getMessage());
    }

    /** Uma lista por comprador na rodada; o resto da RN-02 é de {@link ListaDeCompras}. */
    private ListaDeCompras novaListaDaRodada(String compradorId, Map<String, Integer> itens) {
        String comprador = IdentificadorDeComprador.validado(compradorId);
        if (listas.containsKey(comprador)) {
            throw new EntradaInvalidaException(SEGUNDA_LISTA);
        }
        return ListaDeCompras.validada(comprador, itens);
    }

    // fecha a rodada: cota, compra e divide
    public ResultadoRodada fecharRodada() {
        if (listas.isEmpty()) {
            throw new IllegalStateException("Não há listas de compras pendentes");
        }
        Map<String, Integer> lote = agruparLote().itens();

        // pede cotacao pra todo mundo
        Cotador cotador = new Cotador();
        List<Cotacao> cotacoes = cotador.cotarTodos(mercados, lote);
        if (cotacoes.isEmpty()) {
            throw new SemCotacaoValidaException("Nenhum mercado apresentou uma cotação válida");
        }
        List<Cotacao> cotacoesOrdenadas = ordenarCotacoes(cotacoes);
        CompraDaRodada compra = comprarComFailover(cotacoesOrdenadas, lote);
        try {
            return persistirPedidos(compra);
        } finally {
            if (compra.protocolo() != null) {
                listas.clear();
            }
        }
    }

    private ResultadoRodada persistirPedidos(CompraDaRodada compra) {
        Cotacao melhorCotacao = compra.cotacao();
        String nomeVencedor = melhorCotacao != null ? melhorCotacao.nome() : null;
        Map<String, BigDecimal> melhorPrecos = melhorCotacao != null ? melhorCotacao.precosUnitarios() : null;
        String protocolo = compra.protocolo();
        BigDecimal freteLote = melhorCotacao != null ? melhorCotacao.frete() : null;
        double totalLote = 0;
        List<Pedido> pedidos = new ArrayList<>();
        List<ListaDeCompras> listasOrdenadas = listas.values().stream()
                .sorted(Comparator.comparing(ListaDeCompras::compradorId))
                .toList();
        PersistenciaException falhaNaPersistencia = null;
        // divide entre os compradores
        for (ListaDeCompras lista : listasOrdenadas) {
            double f = Rateio.calcularFreteIndividual(freteLote, listas.size());
            Pedido p = montarPedido(lista, nomeVencedor, protocolo, melhorPrecos, f);
            totalLote += p.getSubtotal().doubleValue() + f;
            pedidos.add(p);
            try {
                repo.salvar(p);
            } catch (RuntimeException falha) {
                if (falhaNaPersistencia == null) {
                    falhaNaPersistencia = new PersistenciaException(
                            "Falha ao salvar pedidos do mercado %s com protocolo %s"
                                    .formatted(nomeVencedor, protocolo),
                            falha);
                } else {
                    falhaNaPersistencia.addSuppressed(falha);
                }
            }
        }
        if (falhaNaPersistencia != null) {
            throw falhaNaPersistencia;
        }
        return new ResultadoRodada(nomeVencedor, protocolo,
                BigDecimal.valueOf(Rateio.arredondar(totalLote)), pedidos);
    }

    private static List<Cotacao> ordenarCotacoes(List<Cotacao> cotacoes) {
        // Mantém o total e o limite legados até a integração da RN-05.
        return cotacoes.stream()
                .filter(cotacao -> cotacao.total() < LIMITE_INICIAL_TOTAL_COTACAO)
                .sorted(Comparator.comparingDouble(Cotacao::total).thenComparing(Cotacao::nome))
                .toList();
    }

    private CompraDaRodada comprarComFailover(List<Cotacao> cotacoesOrdenadas, Map<String, Integer> lote) {
        if (cotacoesOrdenadas.isEmpty()) {
            // Todas as cotações válidas ficaram acima ou no limite legado da ordenação.
            return new CompraDaRodada(null, null);
        }
        Set<Mercado> mercadosTentados = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Cotacao cotacao : cotacoesOrdenadas) {
            if (!mercadosTentados.add(cotacao.mercado())) {
                continue;
            }
            try {
                return tentarCompra(cotacao, lote);
            } catch (MercadoIndisponivelException | RuntimeException e) {
                e.printStackTrace();
            } catch (ProtocoloAusenteException e) {
                // Sem confirmação, segue para a próxima cotação.
            }
        }
        throw new CompraNaoRealizadaException("Nenhum mercado confirmou a compra");
    }

    private static CompraDaRodada tentarCompra(Cotacao cotacao, Map<String, Integer> lote)
            throws MercadoIndisponivelException, ProtocoloAusenteException {
        String protocolo = cotacao.mercado().comprar(lote, cotacao.precosUnitarios());
        if (protocolo == null || protocolo.isBlank()) {
            throw new ProtocoloAusenteException();
        }
        return new CompraDaRodada(cotacao, protocolo);
    }

    private static final class ProtocoloAusenteException extends Exception {}

    private record CompraDaRodada(Cotacao cotacao, String protocolo) {}

    // monta o pedido de um comprador: valor de cada SKU, subtotal, parte do frete e total
    private Pedido montarPedido(
            ListaDeCompras lista,
            String nomeVencedor,
            String protocolo,
            Map<String, BigDecimal> precos,
            double f) {

        String c = lista.compradorId();
        Map<String, Integer> l = lista.itens();
        double sub = 0;
        Map<String, BigDecimal> valores = new HashMap<>();

        for (String sku : l.keySet()) {
            double v = Rateio.calcularValorSku(
                    precos.get(sku), l.get(sku));

            valores.put(sku, BigDecimal.valueOf(v));
            sub += v;
        }

        return new Pedido(
                protocolo + "-" + c,
                c,
                nomeVencedor,
                protocolo,
                l,
                valores,
                BigDecimal.valueOf(sub),
                BigDecimal.valueOf(Rateio.arredondar(f)),
                BigDecimal.valueOf(Rateio.arredondar(sub + f)));
    }

    // junta todas as listas: soma as quantidades por SKU, ordenado por SKU
    private Lote agruparLote() {
        return Lote.agrupar(listas.values());
    }
}
