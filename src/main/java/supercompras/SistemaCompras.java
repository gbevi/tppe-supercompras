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

    private static final Comparator<Cotacao> ORDEM_DAS_COTACOES = Comparator
            .comparing(Cotacao::total)
            .thenComparing(Cotacao::nome);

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
            listas.clear();
        }
    }

    private static List<Cotacao> ordenarCotacoes(List<Cotacao> cotacoes) {
        return cotacoes.stream().sorted(ORDEM_DAS_COTACOES).toList();
    }

    private CompraDaRodada comprarComFailover(List<Cotacao> cotacoesOrdenadas, Map<String, Integer> lote) {
        Set<Mercado> mercadosTentados = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Cotacao cotacao : cotacoesOrdenadas) {
            if (!mercadosTentados.add(cotacao.mercado())) {
                continue;
            }
            try {
                return tentarCompra(cotacao, lote);
            } catch (MercadoIndisponivelException | RuntimeException e) {
                registrarCompraNaoConfirmada(cotacao.nome(), "falha ao comprar no mercado");
            } catch (ProtocoloAusenteException e) {
                // Sem confirmação, segue para a próxima cotação.
            }
        }
        throw new CompraNaoRealizadaException("Nenhum mercado confirmou a compra");
    }

    private static void registrarCompraNaoConfirmada(String nome, String motivo) {
        LOGGER.warning("compra não confirmada (" + LogSeguro.umaLinha(nome) + "): " + motivo);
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

    private Map<String, Map<String, BigDecimal>> ratearItens(
            Map<String, BigDecimal> linhasDoLote) {

        Map<String, Map<String, Long>> quantidadesPorSku =
                new HashMap<>();

        Map<String, Map<String, BigDecimal>> valoresPorComprador =
                new HashMap<>();

        for (ListaDeCompras lista : listas.values()) {
            String comprador = lista.compradorId();

            valoresPorComprador.put(comprador, new HashMap<>());

            for (var item : lista.itens().entrySet()) {
                quantidadesPorSku
                        .computeIfAbsent(
                                item.getKey(),
                                sku -> new HashMap<>())
                        .put(comprador, item.getValue().longValue());
            }
        }

        for (var entrada : quantidadesPorSku.entrySet()) {
            String sku = entrada.getKey();

            Map<String, BigDecimal> parcelas = Rateio.ratearSku(
                    linhasDoLote.get(sku),
                    entrada.getValue());

            for (var parcela : parcelas.entrySet()) {
                valoresPorComprador
                        .get(parcela.getKey())
                        .put(sku, parcela.getValue());
            }
        }

        return valoresPorComprador;
    }

    private Map<String, BigDecimal> calcularSubtotais(
            Map<String, Map<String, BigDecimal>> valoresPorComprador) {

        Map<String, BigDecimal> subtotais = new HashMap<>();

        for (var entrada : valoresPorComprador.entrySet()) {
            BigDecimal subtotal = new BigDecimal("0.00");

            for (BigDecimal valor : entrada.getValue().values()) {
                subtotal = subtotal.add(valor);
            }

            subtotais.put(entrada.getKey(), subtotal);
        }

        return subtotais;
    }

    private ResultadoRodada persistirPedidos(CompraDaRodada compra) {
        Cotacao cotacao = compra.cotacao();
        String nomeVencedor = cotacao.nome();
        String protocolo = compra.protocolo();
        List<Pedido> pedidos = new ArrayList<>();
        PersistenciaException falhaNaPersistencia = null;

        Map<String, Map<String, BigDecimal>> valoresPorComprador =
                ratearItens(cotacao.linhasDoLote());

        Map<String, BigDecimal> subtotais =
                calcularSubtotais(valoresPorComprador);

        Map<String, BigDecimal> fretes =
                Rateio.ratearFrete(cotacao.frete(), subtotais);

        List<ListaDeCompras> listasOrdenadas = new ArrayList<>(listas.values());

        listasOrdenadas.sort(
                Comparator.comparing(ListaDeCompras::compradorId));

        for (ListaDeCompras lista : listasOrdenadas) {
            String comprador = lista.compradorId();

            Pedido p = montarPedido(
                    lista,
                    nomeVencedor,
                    protocolo,
                    valoresPorComprador.get(comprador),
                    subtotais.get(comprador),
                    fretes.get(comprador));


            pedidos.add(p);
            try {
                repo.salvar(p);
            } catch (RuntimeException falha) {
                if (falhaNaPersistencia == null) {
                    falhaNaPersistencia = new PersistenciaException(
                            "Falha ao salvar pedidos do mercado %s com protocolo %s"
                                    .formatted(LogSeguro.umaLinha(nomeVencedor), LogSeguro.umaLinha(protocolo)),
                            falha);
                } else {
                    falhaNaPersistencia.addSuppressed(falha);
                }
            }
        }
        if (falhaNaPersistencia != null) {
            throw falhaNaPersistencia;
        }

        return new ResultadoRodada(nomeVencedor, protocolo, cotacao.total(), pedidos);
    }

    private Pedido montarPedido(
            ListaDeCompras lista,
            String nomeVencedor,
            String protocolo,
            Map<String, BigDecimal> valores,
            BigDecimal subtotal,
            BigDecimal frete) {

        String comprador = lista.compradorId();

        return new Pedido(
                protocolo + "-" + comprador,
                comprador,
                nomeVencedor,
                protocolo,
                lista.itens(),
                valores,
                subtotal,
                frete,
                subtotal.add(frete));
    }

    // junta todas as listas: soma as quantidades por SKU, ordenado por SKU
    private Lote agruparLote() {
        return Lote.agrupar(listas.values());
    }
}
