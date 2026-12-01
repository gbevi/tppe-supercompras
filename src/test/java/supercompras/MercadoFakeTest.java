package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import org.junit.Test;

/** Garante que o dublê {@link MercadoFake} faz o que os outros testes esperam dele. */
public class MercadoFakeTest {

    private static Map<String, Integer> lote() {
        Map<String, Integer> lote = new HashMap<>();
        lote.put("LEI-0001", 3);
        lote.put("ARR-0001", 1);
        return lote;
    }

    @Test
    public void devolvePrecosConfiguradosEOmiteSkuSemPreco() throws Exception {
        MercadoFake m = new MercadoFake("A").preco("LEI-0001", "5.00");

        Map<String, BigDecimal> precos = m.cotarPrecosUnitarios(lote());

        assertEquals(new BigDecimal("5.00"), precos.get("LEI-0001"));
        assertFalse(precos.containsKey("ARR-0001"));
    }

    @Test
    public void precoPadraoCobreSkuSemPrecoProprio() throws Exception {
        MercadoFake m = new MercadoFake("A").precoPadrao("2.50").preco("LEI-0001", "5.00");

        Map<String, BigDecimal> precos = m.cotarPrecosUnitarios(lote());

        assertEquals(new BigDecimal("5.00"), precos.get("LEI-0001"));
        assertEquals(new BigDecimal("2.50"), precos.get("ARR-0001"));
    }

    @Test
    public void devolveFreteEProtocoloConfigurados() throws Exception {
        MercadoFake m = new MercadoFake("A").frete("10.00").protocolo("P-1");

        assertEquals(new BigDecimal("10.00"), m.frete(lote()));
        assertEquals("P-1", m.comprar(lote(), new HashMap<>()));
    }

    @Test
    public void aceitaNomeEProtocoloNulos() throws Exception {
        MercadoFake m = new MercadoFake(null).protocolo(null);

        assertNull(m.nome());
        assertNull(m.comprar(lote(), new HashMap<>()));
    }

    @Test
    public void lancaAFalhaConfiguradaEmCadaChamada() throws Exception {
        MercadoIndisponivelException indisponivel = new MercadoIndisponivelException("fora do ar");
        RuntimeException bug = new IllegalStateException("bug");
        Error grave = new OutOfMemoryError("sem memória");
        MercadoFake m = new MercadoFake("A")
                .falhaAoCotar(indisponivel)
                .falhaNoFrete(bug)
                .falhaAoComprar(grave);

        try {
            m.cotarPrecosUnitarios(lote());
            fail();
        } catch (MercadoIndisponivelException e) {
            assertSame(indisponivel, e);
        }
        try {
            m.frete(lote());
            fail();
        } catch (Exception e) {
            assertSame(bug, e);
        }
        try {
            m.comprar(lote(), new HashMap<>());
            fail();
        } catch (OutOfMemoryError e) {
            assertSame(grave, e);
        }
    }

    @Test(expected = IllegalArgumentException.class)
    public void recusaExcecaoVerificadaQueOMercadoNaoPodeLancar() {
        new MercadoFake("A").falhaAoCotar(new java.io.IOException("não declarada"));
    }

    @Test
    public void contaChamadasERegistraCopiaDoQueRecebeu() throws Exception {
        MercadoFake m = new MercadoFake("A").preco("LEI-0001", "5.00");
        Map<String, Integer> lote = lote();
        Map<String, BigDecimal> precos = new HashMap<>();
        precos.put("LEI-0001", new BigDecimal("5.00"));

        m.cotarPrecosUnitarios(lote);
        m.frete(lote);
        m.comprar(lote, precos);
        lote.put("OUT-0001", 7);

        assertEquals(1, m.chamadasCotar());
        assertEquals(1, m.chamadasFrete());
        assertEquals(1, m.chamadasComprar());
        assertEquals(lote(), m.loteRecebidoNaCotacao());
        assertEquals(lote(), m.loteRecebidoNoFrete());
        assertEquals(lote(), m.loteRecebidoNaCompra());
        assertEquals(precos, m.precosRecebidosNaCompra());
    }

    @Test
    public void mercadoHostilAlteraOsPrecosQueJaDevolveu() throws Exception {
        MercadoFake m = new MercadoFake("A").preco("LEI-0001", "5.00").mutaPrecosDevolvidos();

        Map<String, BigDecimal> precos = m.cotarPrecosUnitarios(lote());
        m.frete(lote());

        assertEquals(MercadoFake.PRECO_ADULTERADO, precos.get("LEI-0001"));
    }

    @Test
    public void mercadoHostilConsegueAlterarLoteEPrecosMutaveis() throws Exception {
        MercadoFake m = new MercadoFake("A").tentaAlterarLoteRecebido().tentaAlterarPrecosRecebidos();
        Map<String, Integer> lote = lote();
        Map<String, BigDecimal> precos = new HashMap<>();
        precos.put("LEI-0001", new BigDecimal("5.00"));

        m.comprar(lote, precos);

        assertTrue(m.conseguiuAlterarLote());
        assertTrue(lote.containsKey(MercadoFake.SKU_INVASOR));
        assertTrue(m.conseguiuAlterarPrecos());
        assertEquals(MercadoFake.PRECO_ADULTERADO, precos.get("LEI-0001"));
    }

    @Test
    public void mercadoHostilNaoConsegueAlterarLoteEPrecosImutaveis() throws Exception {
        MercadoFake m = new MercadoFake("A").tentaAlterarLoteRecebido().tentaAlterarPrecosRecebidos();

        m.comprar(Map.copyOf(lote()), Map.of("LEI-0001", new BigDecimal("5.00")));

        assertFalse(m.conseguiuAlterarLote());
        assertFalse(m.conseguiuAlterarPrecos());
    }
}
