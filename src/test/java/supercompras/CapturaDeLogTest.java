package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.junit.Test;

/** Garante que o dublê {@link CapturaDeLog} faz o que os outros testes esperam dele. */
public class CapturaDeLogTest {

    private static final Logger LOG = Logger.getLogger(CapturaDeLogTest.class.getName());

    @Test
    public void capturaRegistrosQueChegamAoLoggerRaiz() {
        try (CapturaDeLog log = new CapturaDeLog()) {
            LOG.info("informação");
            LOG.warning("aviso");
            LOG.severe("grave");

            assertEquals(3, log.registros().size());
            assertEquals(2, log.registrosNoMinimo(Level.WARNING).size());
            assertEquals(List.of("informação", "aviso", "grave"), log.mensagens());
        }
    }

    @Test
    public void formataParametrosDaMensagem() {
        try (CapturaDeLog log = new CapturaDeLog()) {
            LOG.log(Level.WARNING, "lista rejeitada: {0}", "motivo");

            assertEquals(List.of("lista rejeitada: motivo"), log.mensagens());
        }
    }

    @Test
    public void procuraTextoNaMensagemENaExcecaoAnexada() {
        try (CapturaDeLog log = new CapturaDeLog()) {
            LOG.log(Level.WARNING, "mercado desclassificado", new IllegalStateException("segredo"));

            assertTrue(log.algumContem("desclassificado"));
            assertTrue(log.algumContem("segredo"));
            assertTrue(log.nenhumContem("Ana"));
        }
    }

    @Test
    public void detectaQuebraDeLinhaNaMensagem() {
        try (CapturaDeLog log = new CapturaDeLog()) {
            LOG.warning("uma linha");
            assertTrue(log.todosEmUmaLinha());

            LOG.warning("duas\nlinhas");
            assertFalse(log.todosEmUmaLinha());
        }
    }

    @Test
    public void fecharRemoveOHandlerDoLoggerRaiz() {
        CapturaDeLog log = new CapturaDeLog();
        log.close();

        LOG.warning("depois de fechar");

        assertTrue(log.registros().isEmpty());
    }
}
