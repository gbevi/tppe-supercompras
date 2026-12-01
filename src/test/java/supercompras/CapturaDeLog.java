package supercompras;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

/**
 * Captura os registros de {@code java.util.logging} que chegam ao logger raiz, do mesmo jeito
 * que a suíte oculta observa o log. Use com try-with-resources, para o handler ser removido:
 * <pre>
 * try (CapturaDeLog log = new CapturaDeLog()) {
 *     sistema.receberLista("Ana", itens);
 *     assertEquals(1, log.registrosNoMinimo(Level.WARNING).size());
 *     assertTrue(log.todosEmUmaLinha());
 *     assertTrue(log.nenhumContem("Ana"));
 * }
 * </pre>
 * O nível do logger raiz não é alterado: por padrão chegam registros de INFO para cima.
 */
final class CapturaDeLog implements AutoCloseable {

    private static final SimpleFormatter FORMATADOR = new SimpleFormatter();

    private final Logger raiz = Logger.getLogger("");
    private final List<LogRecord> registros = new CopyOnWriteArrayList<>();
    private final Handler handler = new Handler() {
        @Override
        public void publish(LogRecord registro) {
            registros.add(registro);
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    };

    CapturaDeLog() {
        handler.setLevel(Level.ALL);
        raiz.addHandler(handler);
    }

    /** Todos os registros capturados, na ordem. */
    List<LogRecord> registros() {
        return List.copyOf(registros);
    }

    /** Registros com nível igual ou acima de {@code minimo} (ex.: WARNING pega WARNING e SEVERE). */
    List<LogRecord> registrosNoMinimo(Level minimo) {
        List<LogRecord> filtrados = new ArrayList<>();
        for (LogRecord registro : registros) {
            if (registro.getLevel().intValue() >= minimo.intValue()) {
                filtrados.add(registro);
            }
        }
        return filtrados;
    }

    /** Mensagens já formatadas (parâmetros {0}, {1}... substituídos), na ordem. */
    List<String> mensagens() {
        List<String> mensagens = new ArrayList<>();
        for (LogRecord registro : registros) {
            mensagens.add(mensagemFormatada(registro));
        }
        return mensagens;
    }

    /** {@code true} se a mensagem (ou a da exceção anexada) de algum registro contém o texto. */
    boolean algumContem(String texto) {
        for (LogRecord registro : registros) {
            if (contem(registro, texto)) {
                return true;
            }
        }
        return false;
    }

    /** {@code true} se nenhum registro contém o texto, nem na mensagem nem na exceção anexada. */
    boolean nenhumContem(String texto) {
        return !algumContem(texto);
    }

    /** {@code true} se nenhuma mensagem tem quebra de linha ({@code \n} ou {@code \r}). */
    boolean todosEmUmaLinha() {
        for (LogRecord registro : registros) {
            String mensagem = mensagemFormatada(registro);
            if (mensagem.indexOf('\n') >= 0 || mensagem.indexOf('\r') >= 0) {
                return false;
            }
        }
        return true;
    }

    /** Remove o handler do logger raiz. */
    @Override
    public void close() {
        raiz.removeHandler(handler);
    }

    private static boolean contem(LogRecord registro, String texto) {
        if (mensagemFormatada(registro).contains(texto)) {
            return true;
        }
        Throwable anexada = registro.getThrown();
        return anexada != null && String.valueOf(anexada.getMessage()).contains(texto);
    }

    private static String mensagemFormatada(LogRecord registro) {
        return String.valueOf(FORMATADOR.formatMessage(registro));
    }
}
