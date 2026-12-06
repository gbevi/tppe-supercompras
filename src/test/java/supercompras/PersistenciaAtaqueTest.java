package supercompras;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import java.util.List;
import java.util.Map;

import org.junit.Test;

public class PersistenciaAtaqueTest {

    @Test
    public void persisteTerceiroPedidoQuandoRepositorioRepeteAExcecao() {
        MercadoFake mercado = new MercadoFake("Mercado")
                .preco("LEI-0001", "5.00")
                .protocolo("P-OK");
        PersistenciaException falhaDoRepositorio = new PersistenciaException("conexão perdida", null);
        RepositorioEmMemoria repositorio = new RepositorioEmMemoria()
                .falhaAoSalvar("ana", falhaDoRepositorio)
                .falhaAoSalvar("bia", falhaDoRepositorio);
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), repositorio);
        Map<String, Integer> itens = Map.of("LEI-0001", 1);
        sistema.receberLista("ana", itens);
        sistema.receberLista("bia", itens);
        sistema.receberLista("caio", itens);

        PersistenciaException falha = assertThrows(PersistenciaException.class, sistema::fecharRodada);

        assertEquals(List.of("ana", "bia", "caio"),
                repositorio.tentativas().stream().map(Pedido::getCompradorId).toList());
        assertEquals(List.of("caio"), repositorio.salvos().stream().map(Pedido::getCompradorId).toList());
        assertSame(falhaDoRepositorio, falha.getCause());
        assertArrayEquals(new Throwable[] {falhaDoRepositorio}, falha.getSuppressed());
    }
}
