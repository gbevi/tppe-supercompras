package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

/**
 * RN-02: o que {@link SistemaCompras#receberLista} aceita e o que rejeita.
 *
 * <p>Tudo é observado pelo contrato: a rejeição pela {@link EntradaInvalidaException} e o que foi
 * aceito pelo lote que chega ao mercado em {@code fecharRodada}.
 */
public class ReceberListaTest {

    private final MercadoFake mercado = new MercadoFake("Mercado A").precoPadrao("1.00").frete("10.00");
    private final SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());

    // ---------- SKU ----------

    @Test
    public void skuNoFormatoEhAceito() {
        sistema.receberLista("ana", lista("LEI-0001", 2));
        sistema.fecharRodada();

        assertEquals(lista("LEI-0001", 2), mercado.loteRecebidoNaCotacao());
    }

    @Test
    public void skuForaDoFormatoEhRejeitado() {
        assertRejeitada("letras minúsculas", lista("lei-0001", 1));
        assertRejeitada("três dígitos", lista("LEI-001", 1));
        assertRejeitada("cinco dígitos", lista("LEI-00001", 1));
        assertRejeitada("quebra de linha no fim", lista("LEI-0001\n", 1));
        assertRejeitada("sublinhado no lugar do hífen", lista("LEI_0001", 1));
        assertRejeitada("dígitos arábico-índicos", lista("LEI-٠٠٠١", 1));
        assertRejeitada("dígitos devanágari", lista("LEI-०००१", 1));
        assertRejeitada("dígitos de largura total", lista("LEI-０００１", 1));
        assertRejeitada("letras de largura total", lista("ＬＥＩ-0001", 1));
    }

    // ---------- quantidade ----------

    @Test
    public void quantidadesNosLimitesSaoAceitas() {
        sistema.receberLista("ana", lista("LEI-0001", 1));
        sistema.receberLista("bia", lista("ARR-0002", 999));
        sistema.fecharRodada();

        Map<String, Integer> esperado = lista("LEI-0001", 1);
        esperado.put("ARR-0002", 999);
        assertEquals(esperado, mercado.loteRecebidoNaCotacao());
    }

    @Test
    public void quantidadeForaDoIntervaloEhRejeitada() {
        assertRejeitada("zero", lista("LEI-0001", 0));
        assertRejeitada("mil", lista("LEI-0001", 1000));
        assertRejeitada("negativa", lista("LEI-0001", -1));
        assertRejeitada("menor inteiro", lista("LEI-0001", Integer.MIN_VALUE));
        assertRejeitada("maior inteiro", lista("LEI-0001", Integer.MAX_VALUE));
    }

    @Test
    public void quantidadeNulaEhRejeitada() {
        assertRejeitada("quantidade nula", lista("LEI-0001", null));
    }

    // ---------- apoio ----------

    /** Uma lista inválida enviada a um sistema novo lança {@link EntradaInvalidaException}. */
    private static void assertRejeitada(String caso, Map<String, Integer> itens) {
        SistemaCompras novo = new SistemaCompras(
                List.of(new MercadoFake("Mercado A").precoPadrao("1.00")), new RepositorioEmMemoria());
        assertThrows(caso, EntradaInvalidaException.class, () -> novo.receberLista("ana", itens));
    }

    /** Lista mutável com um item (LinkedHashMap, como um chamador comum faria). */
    private static Map<String, Integer> lista(String sku, Integer quantidade) {
        Map<String, Integer> itens = new LinkedHashMap<>();
        itens.put(sku, quantidade);
        return itens;
    }
}
