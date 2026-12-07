package supercompras;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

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

    @Test
    public void mensagemDePersistenciaContemContextoEmUmaLinhaSemDetalhesInternos() {
        String nomeMercado = "Mercado\nRegional";
        String protocolo = "P-123\rCONF";
        MercadoFake mercado = new MercadoFake(nomeMercado)
                .preco("LEI-0001", "5.00")
                .protocolo(protocolo);
        PersistenciaException primeiraFalha = new PersistenciaException("credencial de teste: SEGREDO-A", null);
        IllegalStateException segundaFalha = new IllegalStateException("consulta interna de teste: SEGREDO-B");
        RepositorioEmMemoria repositorio = new RepositorioEmMemoria()
                .falhaAoSalvar("ana", primeiraFalha)
                .falhaAoSalvar("bia", segundaFalha);
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), repositorio);
        Map<String, Integer> itens = Map.of("LEI-0001", 1);
        sistema.receberLista("ana", itens);
        sistema.receberLista("bia", itens);

        PersistenciaException falha = assertThrows(PersistenciaException.class, sistema::fecharRodada);

        String mensagem = falha.getMessage();
        assertFalse(mensagem.codePoints().anyMatch(Character::isISOControl));
        assertTrue(mensagem.contains("Mercado\\u000ARegional"));
        assertTrue(mensagem.contains("P-123\\u000DCONF"));
        assertFalse(mensagem.contains("SEGREDO-A"));
        assertFalse(mensagem.contains("SEGREDO-B"));
        assertSame(primeiraFalha, falha.getCause());
        assertArrayEquals(new Throwable[] {segundaFalha}, falha.getSuppressed());

        Pedido pedido = repositorio.tentativas().get(0);
        assertEquals(nomeMercado, pedido.getMercado());
        assertEquals(protocolo, pedido.getProtocolo());
    }
}
