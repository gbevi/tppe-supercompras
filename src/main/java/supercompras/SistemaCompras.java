package supercompras;

import java.math.BigDecimal;
import java.util.*;

/**
 * Compras coletivas de supermercado.
 * (código legado: funciona "na maioria dos casos")
 */
public class SistemaCompras {
    public List<Mercado> mercados;
    public PedidoRepositorio repo;
    private final Map<String, ListaDeCompras> listas = new LinkedHashMap<>();
    static int contador = 0;

    public SistemaCompras(List<Mercado> mercados, PedidoRepositorio repo) {
        this.mercados = mercados;
        this.repo = repo;
    }

    // recebe a lista de um comprador
    public void receberLista(String compradorId, Map<String, Integer> itens) {
        System.out.println("Recebendo lista de " + compradorId + " com itens " + itens);
        if (itens == null) {
            return;
        }
        listas.put(compradorId, new ListaDeCompras(compradorId, itens));
    }

    // fecha a rodada: cota, compra e divide
    public ResultadoRodada fecharRodada() {
        contador++;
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
