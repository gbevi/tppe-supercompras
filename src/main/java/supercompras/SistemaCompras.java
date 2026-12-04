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

    private static final String SEGUNDA_LISTA = "lista de compras rejeitada: o comprador já enviou uma lista nesta rodada";

    public SistemaCompras(List<Mercado> mercados, PedidoRepositorio repo) {
        this.mercados = mercados;
        this.repo = repo;
    }

    /**
     * Recebe a lista de um comprador. Este {@code catch} é o ponto único de log da rejeição: as
     * validações chamadas aqui (a da lista, a da segunda lista e, quando entrar, a do comprador
     * pela RN-01) só lançam {@link EntradaInvalidaException} com mensagem genérica e não registram
     * nada, para que cada rejeição gere exatamente um WARNING.
     */
    public void receberLista(String compradorId, Map<String, Integer> itens) {
        try {
            listas.put(compradorId, novaListaDaRodada(compradorId, itens));
        } catch (EntradaInvalidaException rejeicao) {
            LOGGER.warning(rejeicao.getMessage());
            throw rejeicao;
        }
    }

    /** Uma lista por comprador na rodada; o resto da RN-02 é de {@link ListaDeCompras}. */
    private ListaDeCompras novaListaDaRodada(String compradorId, Map<String, Integer> itens) {
        if (listas.containsKey(compradorId)) {
            throw new EntradaInvalidaException(SEGUNDA_LISTA);
        }
        return ListaDeCompras.validada(compradorId, itens);
    }

    // fecha a rodada: cota, compra e divide
    public ResultadoRodada fecharRodada() {
        Map<String, Integer> lote = agruparLote().itens();
        // pede cotacao pra todo mundo
        Mercado vencedor = null;
        double melhorTotal = 999999999;
        Map<String, BigDecimal> melhorPrecos = null;
        for (Mercado m : mercados) {
            double total = 0;
            Map<String, BigDecimal> precos = null;
            try {
                precos = m.cotarPrecosUnitarios(lote);
                for (String sku : lote.keySet()) {
                    BigDecimal p = precos.get(sku);
                    if (p == null) {
                        total += 0;
                    } else {
                        total += p.doubleValue() * lote.get(sku);
                    }
                }
                // frete a gente soma depois
            } catch (Throwable t) {
                System.out.println("erro no mercado " + m.nome());
                continue;
            }
            if (total < melhorTotal) {
                melhorTotal = total;
                vencedor = m;
                melhorPrecos = precos;
            }
        }
        // compra
        String protocolo = null;
        try {
            protocolo = vencedor.comprar(lote, melhorPrecos);
        } catch (Exception e) {
            e.printStackTrace();
        }
        String mercadoVencedor = vencedor.nome();
        BigDecimal freteLote = null;
        try {
            freteLote = vencedor.frete(lote);
        } catch (Exception e) {
        }
        double totalLote = 0;
        List<Pedido> pedidos = new ArrayList<>();
        // divide entre os compradores
        for (ListaDeCompras lista : listas.values()) {
            double f = freteLote.doubleValue() / listas.size();
            Pedido p = montarPedido(lista, vencedor, protocolo, melhorPrecos, f);
            totalLote += p.getSubtotal().doubleValue() + f;
            pedidos.add(p);
            repo.salvar(p);
        }
        ResultadoRodada r = new ResultadoRodada(mercadoVencedor, protocolo,
                BigDecimal.valueOf(Math.round(totalLote * 100) / 100.0), pedidos);
        listas.clear();
        return r;
    }

    // monta o pedido de um comprador: valor de cada SKU, subtotal, parte do frete e total
    private Pedido montarPedido(ListaDeCompras lista, Mercado vencedor, String protocolo,
                                Map<String, BigDecimal> precos, double f) {
        String c = lista.compradorId();
        Map<String, Integer> l = lista.itens();
        double sub = 0;
        Map<String, BigDecimal> valores = new HashMap<>();
        for (String sku : l.keySet()) {
            double v = precos.get(sku).doubleValue() * l.get(sku);
            v = Math.round(v * 100) / 100.0;
            valores.put(sku, BigDecimal.valueOf(v));
            sub += v;
        }
        return new Pedido(protocolo + "-" + c, c, vencedor.nome(), protocolo, l, valores,
                BigDecimal.valueOf(sub),
                BigDecimal.valueOf(Math.round(f * 100) / 100.0),
                BigDecimal.valueOf(Math.round((sub + f) * 100) / 100.0));
    }

    // junta todas as listas: soma as quantidades por SKU, ordenado por SKU
    private Lote agruparLote() {
        return Lote.agrupar(listas.values());
    }
}
