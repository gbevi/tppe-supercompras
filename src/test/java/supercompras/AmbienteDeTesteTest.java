package supercompras;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Protege o próprio ambiente de teste: a suíte oculta roda com {@code -ea}, e o
 * {@link ContratoApiTest} guarda a API congelada (seção 5 do README). Se alguém rodar sem
 * {@code -ea} ou apagar o teste de contrato, este teste falha.
 */
public class AmbienteDeTesteTest {

    @Test
    public void assercoesEstaoLigadas() {
        boolean ligadas = false;
        assert ligadas = true;
        assertTrue("rode os testes com -ea (o test.sh já faz isso)", ligadas);
    }

    @Test
    public void testeDeContratoContinuaNoRepositorio() throws ClassNotFoundException {
        Class<?> contrato = Class.forName("supercompras.ContratoApiTest");
        assertTrue(contrato.getDeclaredMethods().length > 0);
    }
}
