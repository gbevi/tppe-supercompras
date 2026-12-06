package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

public class LogSeguroTest {

    @Test
    public void textoVisivelPassaLiteralmente() {
        String nome = "Mercado 'São João'; DROP TABLE pedido; --";

        assertEquals(nome, LogSeguro.umaLinha(nome));
    }

    @Test
    public void valorNuloViraTextoSemLancar() {
        assertNotNull(LogSeguro.umaLinha(null));
    }

    @Test
    public void quebrasDeLinhaNaoSobrevivem() {
        String linha = LogSeguro.umaLinha("a\nb\rc\r\nd");

        assertFalse(linha.contains("\n"));
        assertFalse(linha.contains("\r"));
    }

    @Test
    public void separadoresDeLinhaUnicodeNaoSobrevivem() {
        for (String separador : List.of("\u2028", "\u2029", "\u0085", "\u000B", "\u000C")) {
            assertSemCaractereInvisivel(LogSeguro.umaLinha("Mercado" + separador + "GRAVE: forjado"));
        }
    }

    @Test
    public void controlesDeTerminalNaoSobrevivem() {
        assertSemCaractereInvisivel(LogSeguro.umaLinha("Mercado \u001B[2K\u001B[1GGRAVE: forjado"));
        assertSemCaractereInvisivel(LogSeguro.umaLinha("Mercado\u0000\u0007\u0008"));
    }

    @Test
    public void caracteresDeFormatacaoInvisiveisNaoSobrevivem() {
        assertSemCaractereInvisivel(LogSeguro.umaLinha("Mercado \u202Eodagerga\u202C"));
        assertSemCaractereInvisivel(LogSeguro.umaLinha("Merc\u200Bado\uFEFF"));
    }

    @Test
    public void valorGiganteEhCortadoNoLog() {
        String linha = LogSeguro.umaLinha("M".repeat(1_000_000));

        assertTrue(linha.length() <= 100);
        assertTrue(linha.startsWith("MMMMMMMMMM"));
    }

    @Test
    public void corteNaoPartePareSubstituto() {
        String linha = LogSeguro.umaLinha("🛒".repeat(1_000));

        assertTrue(linha.length() <= 100);
        assertTrue(linha.codePoints().noneMatch(caractere -> Character.getType(caractere) == Character.SURROGATE));
    }

    private static void assertSemCaractereInvisivel(String linha) {
        linha.codePoints().forEach(caractere -> {
            int tipo = Character.getType(caractere);
            assertFalse(String.format("U+%04X", caractere), Character.isISOControl(caractere)
                    || tipo == Character.LINE_SEPARATOR
                    || tipo == Character.PARAGRAPH_SEPARATOR
                    || tipo == Character.FORMAT);
        });
    }
}
