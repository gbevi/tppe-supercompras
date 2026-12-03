package supercompras;

import java.math.BigDecimal;
import java.util.*;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Compras coletivas de supermercado.
 * (código legado: funciona "na maioria dos casos")
 */
public class SistemaCompras {
    public List<Mercado> mercados;
    public PedidoRepositorio repo;
    private final Map<String, ListaDeCompras> listas = new LinkedHashMap<>();
    static int contador = 0;

    private static final Logger LOGGER = Logger.getLogger(SistemaCompras.class.getName());

    private static final Pattern SKU = Pattern.compile("[A-Z]{3}-[0-9]{4}");

    private static final String SEGUNDA_LISTA = "lista de compras rejeitada: o comprador já enviou uma lista nesta rodada";

    private static final String TAMANHO_INVALIDO = "lista de compras rejeitada: a lista deve ter de 1 a 20 itens";

    private static final String SKU_FORA_DO_FORMATO = "lista de compras rejeitada: SKU fora do formato exigido";

    private static final String QUANTIDADE_INVALIDA = "lista de compras rejeitada: quantidade fora do intervalo de 1 a 999";

    public SistemaCompras(List<Mercado> mercados, PedidoRepositorio repo) {
        this.mercados = mercados;
        this.repo = repo;
    }

    // recebe a lista de um comprador
    public void receberLista(String compradorId, Map<String, Integer> itens) {
        if (listas.containsKey(compradorId)) {
            throw rejeitar(SEGUNDA_LISTA);
        }
        if (itens == null || itens.isEmpty() || itens.size() > 20) {
            throw rejeitar(TAMANHO_INVALIDO);
        }
        for (Map.Entry<String, Integer> item : itens.entrySet()) {
            String sku = item.getKey();
            if (sku == null || !SKU.matcher(sku).matches()) {
                throw rejeitar(SKU_FORA_DO_FORMATO);
            }
            Integer quantidade = item.getValue();
            if (quantidade == null || quantidade < 1 || quantidade > 999) {
                throw rejeitar(QUANTIDADE_INVALIDA);
            }
        }
        listas.put(compradorId, new ListaDeCompras(compradorId, itens));
    }

    /** Registra a rejeição em uma linha, sem a entrada bruta, e devolve a exceção para lançar. */
    private static EntradaInvalidaException rejeitar(String motivo) {
        LOGGER.warning(motivo);
        return new EntradaInvalidaException(motivo);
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
        ResultadoRodada r = new ResultadoRodada();
        r.mercadoVencedor = vencedor.nome();
        r.protocolo = protocolo;
        BigDecimal freteLote = null;
        try {
            freteLote = vencedor.frete(lote);
        } catch (Exception e) {
        }
        double totalLote = 0;
        // divide entre os compradores
        for (ListaDeCompras lista : listas.values()) {
            String c = lista.compradorId();
            Map<String, Integer> l = lista.itens();
            Pedido p = new Pedido();
            p.setId(protocolo + "-" + c);
            p.setCompradorId(c);
            p.setMercado(vencedor.nome());
            p.setProtocolo(protocolo);
            p.setItens(l);
            double sub = 0;
            Map<String, BigDecimal> valores = new HashMap<>();
            for (String sku : l.keySet()) {
                double v = melhorPrecos.get(sku).doubleValue() * l.get(sku);
                v = Math.round(v * 100) / 100.0;
                valores.put(sku, BigDecimal.valueOf(v));
                sub += v;
            }
            p.setValoresPorSku(valores);
            p.setSubtotal(BigDecimal.valueOf(sub));
            double f = freteLote.doubleValue() / listas.size();
            p.setFrete(BigDecimal.valueOf(Math.round(f * 100) / 100.0));
            p.setTotal(BigDecimal.valueOf(Math.round((sub + f) * 100) / 100.0));
            totalLote += sub + f;
            r.pedidos.add(p);
            repo.salvar(p);
        }
        r.totalLote = BigDecimal.valueOf(Math.round(totalLote * 100) / 100.0);
        listas.clear();
        return r;
    }

    // junta todas as listas: soma as quantidades por SKU, ordenado por SKU
    private Lote agruparLote() {
        return Lote.agrupar(listas.values());
    }
}
