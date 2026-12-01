package supercompras;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Dublê configurável de {@link Mercado}, compartilhado pelos testes do grupo.
 *
 * <p>Configuração em estilo fluente:
 * <pre>
 * MercadoFake a = new MercadoFake("A")
 *         .preco("LEI-0001", "5.00")
 *         .frete("10.00")
 *         .protocolo("P-1");
 * MercadoFake b = new MercadoFake("B").falhaAoComprar(new MercadoIndisponivelException("fora do ar"));
 * </pre>
 *
 * <p>Também simula mercados hostis: pode alterar o mapa de preços que já devolveu
 * ({@link #mutaPrecosDevolvidos()}) e tentar alterar o lote e os preços que recebe
 * ({@link #tentaAlterarLoteRecebido()}, {@link #tentaAlterarPrecosRecebidos()}).
 * Tudo o que recebe fica registrado como cópia, para o teste conferir depois.
 */
final class MercadoFake implements Mercado {

    /** Valor que o mercado hostil grava nos preços que já devolveu ou que recebeu. */
    static final BigDecimal PRECO_ADULTERADO = new BigDecimal("0.01");

    /** SKU que o mercado hostil tenta inserir no lote recebido. */
    static final String SKU_INVASOR = "HAC-9999";

    private final String nome;
    private final Map<String, BigDecimal> precos = new LinkedHashMap<>();
    private BigDecimal precoPadrao;
    private BigDecimal frete = new BigDecimal("0.00");
    private String protocolo;

    private Throwable falhaAoCotar;
    private Throwable falhaNoFrete;
    private Throwable falhaAoComprar;

    private boolean mutaPrecosDevolvidos;
    private boolean tentaAlterarLoteRecebido;
    private boolean tentaAlterarPrecosRecebidos;

    private int chamadasCotar;
    private int chamadasFrete;
    private int chamadasComprar;
    private Map<String, Integer> loteRecebidoNaCotacao;
    private Map<String, Integer> loteRecebidoNoFrete;
    private Map<String, Integer> loteRecebidoNaCompra;
    private Map<String, BigDecimal> precosRecebidosNaCompra;
    private Map<String, BigDecimal> ultimosPrecosDevolvidos;
    private boolean conseguiuAlterarLote;
    private boolean conseguiuAlterarPrecos;

    /** O nome pode ser nulo ou em branco, para simular mercado que devolve lixo. */
    MercadoFake(String nome) {
        this.nome = nome;
        this.protocolo = "PROTO-" + nome;
    }

    // ---------- configuração ----------

    MercadoFake preco(String sku, String precoUnitario) {
        return preco(sku, new BigDecimal(precoUnitario));
    }

    /** Aceita nulo, para simular preço ausente no valor (diferente de SKU ausente). */
    MercadoFake preco(String sku, BigDecimal precoUnitario) {
        precos.put(sku, precoUnitario);
        return this;
    }

    /** Preço usado para todo SKU do lote que não tenha preço próprio. */
    MercadoFake precoPadrao(String precoUnitario) {
        this.precoPadrao = new BigDecimal(precoUnitario);
        return this;
    }

    MercadoFake frete(String valor) {
        return frete(new BigDecimal(valor));
    }

    /** Aceita nulo, para simular frete ausente. */
    MercadoFake frete(BigDecimal valor) {
        this.frete = valor;
        return this;
    }

    /** Aceita nulo ou em branco, para simular compra sem protocolo válido. */
    MercadoFake protocolo(String protocolo) {
        this.protocolo = protocolo;
        return this;
    }

    /** Falha em toda chamada a {@code cotarPrecosUnitarios}. */
    MercadoFake falhaAoCotar(Throwable falha) {
        this.falhaAoCotar = falhaPermitida(falha);
        return this;
    }

    /** Falha em toda chamada a {@code frete}. */
    MercadoFake falhaNoFrete(Throwable falha) {
        this.falhaNoFrete = falhaPermitida(falha);
        return this;
    }

    /** Falha em toda chamada a {@code comprar}. */
    MercadoFake falhaAoComprar(Throwable falha) {
        this.falhaAoComprar = falhaPermitida(falha);
        return this;
    }

    /** Depois de devolver os preços, troca todos por {@link #PRECO_ADULTERADO} ao receber {@code frete} ou {@code comprar}. */
    MercadoFake mutaPrecosDevolvidos() {
        this.mutaPrecosDevolvidos = true;
        return this;
    }

    /** Em toda chamada, tenta inserir {@link #SKU_INVASOR} no lote recebido. */
    MercadoFake tentaAlterarLoteRecebido() {
        this.tentaAlterarLoteRecebido = true;
        return this;
    }

    /** Em {@code comprar}, tenta trocar os preços recebidos por {@link #PRECO_ADULTERADO}. */
    MercadoFake tentaAlterarPrecosRecebidos() {
        this.tentaAlterarPrecosRecebidos = true;
        return this;
    }

    // ---------- Mercado ----------

    @Override
    public String nome() {
        return nome;
    }

    @Override
    public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens)
            throws MercadoIndisponivelException {
        chamadasCotar++;
        loteRecebidoNaCotacao = copia(itens);
        atacarLote(itens);
        lancarSeConfigurada(falhaAoCotar);
        Map<String, BigDecimal> devolvidos = new LinkedHashMap<>();
        if (itens != null) {
            for (String sku : itens.keySet()) {
                if (precos.containsKey(sku)) {
                    devolvidos.put(sku, precos.get(sku));
                } else if (precoPadrao != null) {
                    devolvidos.put(sku, precoPadrao);
                }
            }
        }
        ultimosPrecosDevolvidos = devolvidos;
        return devolvidos;
    }

    @Override
    public BigDecimal frete(Map<String, Integer> itens) throws MercadoIndisponivelException {
        chamadasFrete++;
        loteRecebidoNoFrete = copia(itens);
        atacarLote(itens);
        adulterarPrecosDevolvidos();
        lancarSeConfigurada(falhaNoFrete);
        return frete;
    }

    @Override
    public String comprar(Map<String, Integer> itens, Map<String, BigDecimal> precosUnitarios)
            throws MercadoIndisponivelException {
        chamadasComprar++;
        loteRecebidoNaCompra = copia(itens);
        precosRecebidosNaCompra = copia(precosUnitarios);
        atacarLote(itens);
        atacarPrecos(precosUnitarios);
        adulterarPrecosDevolvidos();
        lancarSeConfigurada(falhaAoComprar);
        return protocolo;
    }

    // ---------- leitura pelo teste ----------

    int chamadasCotar() {
        return chamadasCotar;
    }

    int chamadasFrete() {
        return chamadasFrete;
    }

    int chamadasComprar() {
        return chamadasComprar;
    }

    /** Cópia do lote recebido na última cotação ({@code null} se nunca foi cotado). */
    Map<String, Integer> loteRecebidoNaCotacao() {
        return loteRecebidoNaCotacao;
    }

    Map<String, Integer> loteRecebidoNoFrete() {
        return loteRecebidoNoFrete;
    }

    Map<String, Integer> loteRecebidoNaCompra() {
        return loteRecebidoNaCompra;
    }

    Map<String, BigDecimal> precosRecebidosNaCompra() {
        return precosRecebidosNaCompra;
    }

    /** {@code true} se alguma tentativa de alterar o lote recebido funcionou. */
    boolean conseguiuAlterarLote() {
        return conseguiuAlterarLote;
    }

    /** {@code true} se a tentativa de alterar os preços recebidos funcionou. */
    boolean conseguiuAlterarPrecos() {
        return conseguiuAlterarPrecos;
    }

    // ---------- internos ----------

    private void atacarLote(Map<String, Integer> itens) {
        if (!tentaAlterarLoteRecebido || itens == null) {
            return;
        }
        try {
            itens.put(SKU_INVASOR, 999);
            conseguiuAlterarLote = true;
        } catch (UnsupportedOperationException esperado) {
            // o sistema protegeu o lote
        }
    }

    private void atacarPrecos(Map<String, BigDecimal> precosRecebidos) {
        if (!tentaAlterarPrecosRecebidos || precosRecebidos == null) {
            return;
        }
        try {
            precosRecebidos.replaceAll((sku, preco) -> PRECO_ADULTERADO);
            conseguiuAlterarPrecos = true;
        } catch (UnsupportedOperationException esperado) {
            // o sistema protegeu os preços
        }
    }

    private void adulterarPrecosDevolvidos() {
        if (mutaPrecosDevolvidos && ultimosPrecosDevolvidos != null) {
            ultimosPrecosDevolvidos.replaceAll((sku, preco) -> PRECO_ADULTERADO);
        }
    }

    /** Cópia que aceita chaves e valores nulos (Map.copyOf não aceita). */
    private static <V> Map<String, V> copia(Map<String, V> original) {
        return original == null ? null : Collections.unmodifiableMap(new LinkedHashMap<>(original));
    }

    private static Throwable falhaPermitida(Throwable falha) {
        if (falha == null
                || falha instanceof MercadoIndisponivelException
                || falha instanceof RuntimeException
                || falha instanceof Error) {
            return falha;
        }
        throw new IllegalArgumentException("Mercado só pode lançar MercadoIndisponivelException, RuntimeException ou Error");
    }

    private static void lancarSeConfigurada(Throwable falha) throws MercadoIndisponivelException {
        if (falha instanceof MercadoIndisponivelException) {
            throw (MercadoIndisponivelException) falha;
        }
        if (falha instanceof RuntimeException) {
            throw (RuntimeException) falha;
        }
        if (falha instanceof Error) {
            throw (Error) falha;
        }
    }
}
