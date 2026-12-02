package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/**
 * Testes de caracterizacao do comportamento LEGADO na cotacao (RN-04).
 *
 * Registram o que o sistema faz HOJE (mesmo incorreto) para formar a rede
 * de seguranca antes da refatoracao (#12). Serao substituidos na frente C (#13).
 */
public class CotacaoCaracterizacaoTest {

    @Test
    public void catchThrowableEngoleAteErrorDaJvm() {
        MercadoFake comError = new MercadoFake("A")
                .falhaAoCotar(new AssertionError("erro grave da JVM"));
        MercadoFake valido = new MercadoFake("B")
                .preco("LEI-0001", "5.00")
                .frete("2.00")
                .protocolo("P-B");

        SistemaCompras sistema = new SistemaCompras(List.of(comError, valido), repositorioVazio());
        sistema.receberLista("ana", Map.of("LEI-0001", 2));

        // Legado engole Error no catch (Throwable) e segue para o proximo mercado
        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("B", resultado.getMercadoVencedor());
        assertEquals(1, valido.chamadasComprar());
    }

    @Test
    public void skuAusenteContaComoPrecoZeroEMercadoIncompletoVence() {
        // Sem ARR-0001: no legado soma 0 para o SKU ausente (total = 10.00)
        MercadoFake semArroz = new MercadoFake("SemArroz")
                .preco("LEI-0001", "5.00")
                .frete("0.00")
                .protocolo("P-SEM");
        // Completo: tem os dois itens (total = 18.00)
        MercadoFake completo = new MercadoFake("Completo")
                .preco("LEI-0001", "4.00")
                .preco("ARR-0001", "10.00")
                .frete("0.00")
                .protocolo("P-OK");

        SistemaCompras sistema = new SistemaCompras(List.of(semArroz, completo), repositorioVazio());
        sistema.receberLista("ana", Map.of("LEI-0001", 2, "ARR-0001", 1));

        // O legado escolhe SemArroz, chega a chamar comprar() nele e so quebra
        // depois no rateio ao chamar melhorPrecos.get("ARR-0001").doubleValue()
        assertThrows(NullPointerException.class, sistema::fecharRodada);

        assertEquals(1, semArroz.chamadasComprar());
        assertEquals(0, completo.chamadasComprar());
    }

    @Test
    public void freteNaoEntraNaEscolhaDoVencedor() {
        // Itens mais baratos (5.00), mas frete absurdo (100.00) -> total real 105.00
        MercadoFake freteCaro = new MercadoFake("FreteCaro")
                .preco("LEI-0001", "5.00")
                .frete("100.00")
                .protocolo("P-CARO");
        // Itens um pouco mais caros (6.00), frete gratis -> total real 6.00
        MercadoFake freteGratis = new MercadoFake("FreteGratis")
                .preco("LEI-0001", "6.00")
                .frete("0.00")
                .protocolo("P-GRATIS");

        SistemaCompras sistema = new SistemaCompras(List.of(freteCaro, freteGratis), repositorioVazio());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        // Legado ignora o frete na comparacao e so chama frete() do vencedor apos comprar
        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("FreteCaro", resultado.getMercadoVencedor());
        assertEquals(1, freteCaro.chamadasFrete());
        assertEquals(0, freteGratis.chamadasFrete());
    }

    @Test
    public void nomeChamadoDentroDoCatchPodeLancarDeNovoEDerrubarRodada() {
        Mercado nomeExplosivo = new Mercado() {
            @Override
            public String nome() {
                throw new IllegalStateException("falha ao obter nome");
            }

            @Override
            public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens)
                    throws MercadoIndisponivelException {
                throw new MercadoIndisponivelException("mercado fora do ar");
            }

            @Override
            public BigDecimal frete(Map<String, Integer> itens) {
                return BigDecimal.ZERO;
            }

            @Override
            public String comprar(Map<String, Integer> itens, Map<String, BigDecimal> precosUnitarios) {
                return "P-X";
            }
        };

        MercadoFake valido = new MercadoFake("Valido")
                .preco("LEI-0001", "5.00")
                .frete("1.00")
                .protocolo("P-OK");

        SistemaCompras sistema = new SistemaCompras(List.of(nomeExplosivo, valido), repositorioVazio());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        // O catch (Throwable) chama m.nome() para imprimir o erro e a excecao escapa
        assertThrows(IllegalStateException.class, sistema::fecharRodada);
        assertEquals(0, valido.chamadasCotar());
    }

    private static PedidoRepositorio repositorioVazio() {
        return new PedidoRepositorio() {
            @Override
            public void salvar(Pedido pedido) {
            }

            @Override
            public List<Pedido> buscarPorComprador(String compradorId) {
                return Collections.emptyList();
            }
        };
    }
}