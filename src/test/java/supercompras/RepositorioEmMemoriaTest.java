package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.List;
import java.util.Map;

import org.junit.Test;

/** Garante que o dublê {@link RepositorioEmMemoria} faz o que os outros testes esperam dele. */
public class RepositorioEmMemoriaTest {

    private static Pedido pedidoDe(String compradorId) {
        return new Pedido(null, compradorId, null, null, Map.of(), Map.of(), null, null, null);
    }

    @Test
    public void guardaOsPedidosNaOrdemEmQueForamSalvos() {
        RepositorioEmMemoria repo = new RepositorioEmMemoria();
        Pedido bia = pedidoDe("bia");
        Pedido ana = pedidoDe("ana");

        repo.salvar(bia);
        repo.salvar(ana);

        assertEquals(List.of(bia, ana), repo.salvos());
        assertEquals(List.of(bia, ana), repo.tentativas());
    }

    @Test
    public void falhaInjetadaAfetaSoOComprador() {
        RepositorioEmMemoria repo = new RepositorioEmMemoria().falhaAoSalvar("bia");
        Pedido ana = pedidoDe("ana");
        Pedido bia = pedidoDe("bia");
        Pedido caio = pedidoDe("caio");

        repo.salvar(ana);
        try {
            repo.salvar(bia);
            fail();
        } catch (PersistenciaException esperado) {
            assertTrue(esperado.getMessage().contains("bia"));
        }
        repo.salvar(caio);

        assertEquals(List.of(ana, caio), repo.salvos());
        assertEquals(List.of(ana, bia, caio), repo.tentativas());
    }

    @Test
    public void falhaInjetadaPodeSerQualquerRuntimeException() {
        IllegalStateException falha = new IllegalStateException("disco cheio");
        RepositorioEmMemoria repo = new RepositorioEmMemoria().falhaAoSalvar("ana", falha);

        try {
            repo.salvar(pedidoDe("ana"));
            fail();
        } catch (IllegalStateException e) {
            assertSame(falha, e);
        }
    }

    @Test
    public void buscaDevolveSoOsPedidosSalvosDoComprador() {
        RepositorioEmMemoria repo = new RepositorioEmMemoria().falhaAoSalvar("bia");
        Pedido ana = pedidoDe("ana");
        repo.salvar(ana);
        repo.salvar(pedidoDe("caio"));
        try {
            repo.salvar(pedidoDe("bia"));
        } catch (PersistenciaException esperado) {
            // pedido da bia não foi salvo
        }

        assertEquals(List.of(ana), repo.buscarPorComprador("ana"));
        assertEquals(List.of(), repo.buscarPorComprador("bia"));
        assertEquals(List.of(), repo.buscarPorComprador(null));
    }
}
