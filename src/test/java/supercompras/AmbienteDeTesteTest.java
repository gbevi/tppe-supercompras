package supercompras;

import static org.junit.Assert.assertTrue;

import java.lang.reflect.Method;

import org.junit.Test;

/**
 * Protege o próprio ambiente de teste: a suíte oculta roda com {@code -ea}, e o
 * {@link ContratoApiTest} guarda a API congelada (seção 5 do README). Se alguém rodar sem
 * {@code -ea} ou apagar o teste de contrato, este teste falha.
 *
 * <p>É rede contra descuido, não contra má-fé: quem apagar o {@link ContratoApiTest} de
 * propósito também pode apagar este teste.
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
        assertTrue("o ContratoApiTest precisa ter ao menos um método com @Test",
                contarMetodosDeTeste(contrato) > 0);
    }

    private static int contarMetodosDeTeste(Class<?> classe) {
        int total = 0;
        for (Method metodo : classe.getDeclaredMethods()) {
            if (metodo.isAnnotationPresent(Test.class)) {
                total++;
            }
        }
        return total;
    }
}
