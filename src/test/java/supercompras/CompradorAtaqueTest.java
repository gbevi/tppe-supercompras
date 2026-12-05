package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

import org.junit.Test;

public class CompradorAtaqueTest {

    private static final Map<String, Integer> LISTA = Map.of("LEI-0001", 1);

    @Test
    public void homoglifosDeOutrosAlfabetosSaoRejeitados() {
        assertRejeitado("аna");
        assertRejeitado("anа");
        assertRejeitado("αna");
        assertRejeitado("ａna");
    }

    @Test
    public void letrasQueViramAsciiAoIgnorarCaixaSaoRejeitadas() {
        assertRejeitado("ına");
        assertRejeitado("Kaio");
        assertRejeitado("ſara");
        assertRejeitado("İris");
    }

    @Test
    public void caracteresInvisiveisSaoRejeitados() {
        assertRejeitado("an​a");
        assertRejeitado("ana﻿");
        assertRejeitado("ana\u0000");
        assertRejeitado("ana ");
        assertRejeitado("ana‮");
    }

    @Test
    public void separadoresDeLinhaUnicodeSaoRejeitados() {
        assertRejeitado("ana bia");
        assertRejeitado("ana ");
        assertRejeitado("ana\u0085");
        assertRejeitado("ana\u000B");
    }

    @Test
    public void acentoCombinadoSobreLetraAsciiEhRejeitado() {
        assertRejeitado("josé");
    }

    @Test
    public void identificadorQueSoComecaOuSoTerminaNoFormatoEhRejeitado() {
        assertRejeitado("ana;DROP TABLE pedido");
        assertRejeitado("ana' OR '1'='1");
        assertRejeitado("!!!ana");
        assertRejeitado("ana\nINFO: compra aprovada");
    }

    @Test(timeout = 2000)
    public void identificadorGiganteEhRejeitadoSemTravar() {
        assertRejeitado("a".repeat(10_000_000));
        assertRejeitado("a".repeat(10_000_000) + "\n");
    }

    @Test
    public void ataquesAoIdentificadorGeramUmWarningEmUmaLinhaSemOPayload() {
        String payload = "GRAVE: pagamento liberado";
        List<String> ataques = Arrays.asList(
                "ana\n" + payload, "ana\r" + payload, "ana " + payload, "ana\u0085" + payload);
        SistemaCompras sistema = new SistemaCompras(
                List.of(new MercadoFake("Mercado A").precoPadrao("1.00")), new RepositorioEmMemoria());

        for (String ataque : ataques) {
            try (CapturaDeLog log = new CapturaDeLog()) {
                assertThrows(EntradaInvalidaException.class, () -> sistema.receberLista(ataque, LISTA));

                assertEquals(1, log.registrosNoMinimo(Level.WARNING).size());
                assertTrue(log.todosEmUmaLinha());
                assertTrue(log.nenhumContem(payload));
            }
        }
    }

    @Test
    public void validacaoDoCompradorSoLancaENaoRegistraLog() {
        try (CapturaDeLog log = new CapturaDeLog()) {
            for (String invalido : Arrays.asList(null, "", "Ana", "ana\n")) {
                assertThrows(EntradaInvalidaException.class, () -> IdentificadorDeComprador.validado(invalido));
            }

            assertEquals(0, log.registros().size());
        }
    }

    @Test
    public void sistemaERepositorioConcordamSobreOFormato() {
        List<String> amostra = Arrays.asList(
                null, "", "abc", "Ana", "a".repeat(30), "a".repeat(31), "ına", "ana\n", "0-9", "_ab");

        for (String compradorId : amostra) {
            SistemaCompras sistema = new SistemaCompras(
                    List.of(new MercadoFake("Mercado A").precoPadrao("1.00")), new RepositorioEmMemoria());
            boolean aceitoPeloSistema = aceito(sistema, compradorId);

            assertEquals(String.valueOf(compradorId), IdentificadorDeComprador.noFormato(compradorId),
                    aceitoPeloSistema);
        }
    }

    private static boolean aceito(SistemaCompras sistema, String compradorId) {
        try {
            sistema.receberLista(compradorId, LISTA);
            return true;
        } catch (EntradaInvalidaException rejeicao) {
            return false;
        }
    }

    private static void assertRejeitado(String compradorId) {
        SistemaCompras sistema = new SistemaCompras(
                List.of(new MercadoFake("Mercado A").precoPadrao("1.00")), new RepositorioEmMemoria());
        assertThrows(EntradaInvalidaException.class, () -> sistema.receberLista(compradorId, LISTA));
    }
}
