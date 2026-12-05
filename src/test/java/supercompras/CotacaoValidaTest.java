package supercompras;

import static org.junit.Assert.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.Test;

/**
 * Testes da RN-04: critérios de validade da cotação de um mercado.
 */
public class CotacaoValidaTest {

    @Test
    public void mercadoComNomeNuloEhDesqualificado() {
        MercadoFake semNome = new MercadoFake(null)
                .preco("LEI-0001", "1.00")
                .frete("0.00")
                .protocolo("P-NULO");
        MercadoFake valido = new MercadoFake("Valido")
                .preco("LEI-0001", "5.00")
                .frete("0.00")
                .protocolo("P-OK");

        SistemaCompras sistema = new SistemaCompras(List.of(semNome, valido), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("Valido", resultado.getMercadoVencedor());
        assertEquals(0, semNome.chamadasComprar());
        assertEquals(1, valido.chamadasComprar());
    }

    @Test
    public void mercadoComNomeVazioEhDesqualificado() {
        MercadoFake nomeVazio = new MercadoFake("")
                .preco("LEI-0001", "1.00")
                .frete("0.00")
                .protocolo("P-VAZIO");
        MercadoFake valido = new MercadoFake("Valido")
                .preco("LEI-0001", "5.00")
                .frete("0.00")
                .protocolo("P-OK");

        SistemaCompras sistema = new SistemaCompras(List.of(nomeVazio, valido), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("Valido", resultado.getMercadoVencedor());
        assertEquals(0, nomeVazio.chamadasComprar());
        assertEquals(1, valido.chamadasComprar());
    }

    @Test
    public void mercadoComNomeApenasEspacosEhDesqualificado() {
        MercadoFake nomeEmBranco = new MercadoFake("   \t ")
                .preco("LEI-0001", "1.00")
                .frete("0.00")
                .protocolo("P-BRANCO");
        MercadoFake valido = new MercadoFake("Valido")
                .preco("LEI-0001", "5.00")
                .frete("0.00")
                .protocolo("P-OK");

        SistemaCompras sistema = new SistemaCompras(List.of(nomeEmBranco, valido), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("Valido", resultado.getMercadoVencedor());
        assertEquals(0, nomeEmBranco.chamadasComprar());
        assertEquals(1, valido.chamadasComprar());
    }
}