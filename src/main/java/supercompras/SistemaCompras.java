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
        Cotacao melhorCotacao = getMelhorCotacao(cotacoes);

        Mercado vencedor = melhorCotacao != null ? melhorCotacao.mercado() : null;
        String nomeVencedor = melhorCotacao != null ? melhorCotacao.nome() : null;
        Map<String, BigDecimal> melhorPrecos = melhorCotacao != null ? melhorCotacao.precosUnitarios() : null;

        // compra
        String protocolo = null;
        try {
            protocolo = vencedor.comprar(lote, melhorPrecos);
        } catch (Exception e) {
            e.printStackTrace();
        }

        BigDecimal freteLote = melhorCotacao != null ? melhorCotacao.frete() : null;

        ResultadoRodada r = montarPedidos(
                nomeVencedor, protocolo, melhorPrecos, freteLote);

        listas.clear();
        return r;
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

    private ResultadoRodada montarPedidos(
            String nomeVencedor,
            String protocolo,
            Map<String, BigDecimal> melhorPrecos,
            BigDecimal freteLote) {

        double totalLote = 0;
        List<Pedido> pedidos = new ArrayList<>();

        Map<String, Map<String, BigDecimal>> valoresPorComprador =
                ratearItens(melhorPrecos);

        for (ListaDeCompras lista : listas.values()) {
            double f = Rateio.calcularFreteIndividual(
                    freteLote, listas.size());

            Pedido p = montarPedido(
                    lista,
                    nomeVencedor,
                    protocolo,
                    valoresPorComprador.get(lista.compradorId()),
                    f);

            totalLote += p.getSubtotal().doubleValue() + f;
            pedidos.add(p);
            repo.salvar(p);
        }

        return new ResultadoRodada(
                nomeVencedor,
                protocolo,
                BigDecimal.valueOf(Rateio.arredondar(totalLote)),
                pedidos);
    }

    // monta o pedido de um comprador: valor de cada SKU, subtotal, parte do frete e total
    private Pedido montarPedido(
            ListaDeCompras lista,
            String nomeVencedor,
            String protocolo,
            Map<String, BigDecimal> valores,
            double f) {

        String c = lista.compradorId();
        Map<String, Integer> l = lista.itens();

        double sub = 0;

        for (BigDecimal valor : valores.values()) {
            sub += valor.doubleValue();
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
