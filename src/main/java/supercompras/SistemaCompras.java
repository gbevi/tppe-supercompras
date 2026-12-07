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
        Map<String, Integer> lote = agruparLote().itens();

        // pede cotacao pra todo mundo
        Cotador cotador = new Cotador();
        List<Cotacao> cotacoes = cotador.cotarTodos(mercados, lote);
        CompraDaRodada compra = comprarComFailover(cotacoes, lote);
        ResultadoRodada resultado = persistirPedidos(compra);
        listas.clear();
        return resultado;
    }

    private Cotacao getMelhorCotacao(List<Cotacao> cotacoes) {
        Cotacao melhorCotacao = null;
        double melhorTotal = LIMITE_INICIAL_TOTAL_COTACAO;
        for (Cotacao cotacao : cotacoes) {
            // frete a gente soma depois
            if (cotacao.total() < melhorTotal) {
                melhorTotal = cotacao.total();
                melhorCotacao = cotacao;
            }
        }
        return melhorCotacao;
    }

    // Nesta etapa, a compra ainda tenta apenas a melhor cotação.
    private CompraDaRodada comprarComFailover(List<Cotacao> cotacoes, Map<String, Integer> lote) {
        Cotacao melhorCotacao = getMelhorCotacao(cotacoes);
        Mercado vencedor = melhorCotacao != null ? melhorCotacao.mercado() : null;
        Map<String, BigDecimal> melhorPrecos = melhorCotacao != null ? melhorCotacao.precosUnitarios() : null;
        try {
            String protocolo = exigirProtocolo(vencedor.comprar(lote, melhorPrecos));
            return new CompraDaRodada(melhorCotacao, protocolo);
        } catch (ProtocoloAusenteException e) {
            // O legado segue com protocolo nulo e sem registrar esse retorno.
        } catch (Exception e) {
            e.printStackTrace();
        }
        return new CompraDaRodada(melhorCotacao, null);
    }

    private static String exigirProtocolo(String protocolo) throws ProtocoloAusenteException {
        if (protocolo == null) {
            throw new ProtocoloAusenteException();
        }
        return protocolo;
    }

    private static final class ProtocoloAusenteException extends Exception {}

    private record CompraDaRodada(Cotacao cotacao, String protocolo) {}

    private Map<String, Map<String, BigDecimal>> ratearItens(
            Map<String, BigDecimal> precos) {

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
                    precos.get(sku),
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
        Cotacao melhorCotacao = compra.cotacao();
        String nomeVencedor = melhorCotacao != null ? melhorCotacao.nome() : null;
        Map<String, BigDecimal> melhorPrecos = melhorCotacao != null ? melhorCotacao.precosUnitarios() : null;
        String protocolo = compra.protocolo();
        BigDecimal freteLote = melhorCotacao != null ? melhorCotacao.frete() : null;

        BigDecimal totalLote = new BigDecimal("0.00");
        List<Pedido> pedidos = new ArrayList<>();

        if (listas.isEmpty()) {
            return new ResultadoRodada(
                    nomeVencedor, protocolo, totalLote, pedidos);
        }

        Map<String, Map<String, BigDecimal>> valoresPorComprador =
                ratearItens(melhorPrecos);

        Map<String, BigDecimal> subtotais =
                calcularSubtotais(valoresPorComprador);

        Map<String, BigDecimal> fretes =
                Rateio.ratearFrete(freteLote, subtotais);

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

            totalLote = totalLote.add(p.getTotal());

            pedidos.add(p);
            repo.salvar(p);
        }

        return new ResultadoRodada(
                nomeVencedor, protocolo, totalLote, pedidos);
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
