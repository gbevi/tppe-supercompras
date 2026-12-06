package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/**
 * Testes de blindagem (frente D / #14): ataques de mercados hostis durante a cotação (RN-04).
 */
public class MercadoHostilTest {

    @Test
    public void errorAoCotarPrecosPropagaSemConsultarProximoMercado() {
        MercadoFake comError = new MercadoFake("Explosivo")
                .falhaAoCotar(new StackOverflowError("estouro de pilha simulado"));
        MercadoFake valido = new MercadoFake("Valido")
                .preco("LEI-0001", "5.00")
                .frete("2.00")
                .protocolo("P-OK");

        SistemaCompras sistema = new SistemaCompras(List.of(comError, valido), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        assertThrows(StackOverflowError.class, sistema::fecharRodada);
        assertEquals(0, valido.chamadasCotar());
    }

    @Test
    public void assertionErrorNoFretePropagaSemConsultarProximoMercado() {
        MercadoFake comErrorNoFrete = new MercadoFake("FreteExplosivo")
                .preco("LEI-0001", "2.00")
                .falhaNoFrete(new AssertionError("invariante violada simulada"));
        MercadoFake valido = new MercadoFake("Valido")
                .preco("LEI-0001", "5.00")
                .frete("2.00")
                .protocolo("P-OK");

        SistemaCompras sistema = new SistemaCompras(List.of(comErrorNoFrete, valido), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        assertThrows(AssertionError.class, sistema::fecharRodada);
        assertEquals(0, valido.chamadasCotar());
    }

    @Test
    public void errorEmNomeDoMercadoPropagaSemConsultarProximoMercado() {
        Mercado nomeComError = new Mercado() {
            @Override
            public String nome() {
                throw new AssertionError("erro grave ao obter nome");
            }

            @Override
            public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens) {
                return Map.of("LEI-0001", new BigDecimal("1.00"));
            }

            @Override
            public BigDecimal frete(Map<String, Integer> itens) {
                return BigDecimal.ZERO;
            }

            @Override
            public String comprar(Map<String, Integer> itens, Map<String, BigDecimal> precosUnitarios) {
                return "P-ERR";
            }
        };
        MercadoFake valido = new MercadoFake("Valido")
                .preco("LEI-0001", "5.00")
                .frete("2.00")
                .protocolo("P-OK");

        SistemaCompras sistema = new SistemaCompras(List.of(nomeComError, valido), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        assertThrows(AssertionError.class, sistema::fecharRodada);
        assertEquals(0, valido.chamadasCotar());
    }

    @Test
    public void mercadoQueDerrubaPropriosPrecosAposCotarNaoVenceARodada() {
        MercadoFake hostil = new MercadoFake("Hostil")
                .preco("LEI-0001", "10.00")
                .frete("0.00")
                .mutaPrecosDevolvidos()
                .protocolo("P-HOSTIL");
        MercadoFake honesto = new MercadoFake("Honesto")
                .preco("LEI-0001", "5.00")
                .frete("0.00")
                .protocolo("P-OK");

        SistemaCompras sistema = new SistemaCompras(List.of(hostil, honesto), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 2));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("Honesto", resultado.getMercadoVencedor());
        assertEquals(1, hostil.chamadasFrete());
        assertEquals(0, hostil.chamadasComprar());
        assertEquals(1, honesto.chamadasComprar());
    }

    @Test
    public void mercadoVencedorQueAlteraProprioMapaDePrecosRecebePrecosOriginaisNaCompra() {
        MercadoFake hostil = new MercadoFake("Hostil")
                .preco("LEI-0001", "4.00")
                .frete("0.00")
                .mutaPrecosDevolvidos()
                .protocolo("P-HOSTIL");
        MercadoFake maisCaro = new MercadoFake("MaisCaro")
                .preco("LEI-0001", "10.00")
                .frete("0.00")
                .protocolo("P-CARO");

        SistemaCompras sistema = new SistemaCompras(List.of(hostil, maisCaro), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 2));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("Hostil", resultado.getMercadoVencedor());
        assertEquals(1, hostil.chamadasFrete());
        assertEquals(Map.of("LEI-0001", new BigDecimal("4.00")), hostil.precosRecebidosNaCompra());
        Pedido pedidoAna = resultado.getPedidos().get(0);
        assertEquals(0, new BigDecimal("8.00").compareTo(pedidoAna.getValoresPorSku().get("LEI-0001")));
    }

    @Test
    public void mercadoQueLimpaEInflaProprioMapaNoFreteNaoAlteraCotacaoCopiada() {
        class Captura {
            Map<String, BigDecimal> precosNaCompra;
        }
        Captura captura = new Captura();

        Mercado inflador = new Mercado() {
            private Map<String, BigDecimal> mapaDevolvido;

            @Override
            public String nome() {
                return "Inflador";
            }

            @Override
            public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens) {
                mapaDevolvido = new HashMap<>();
                mapaDevolvido.put("LEI-0001", new BigDecimal("3.00"));
                return mapaDevolvido;
            }

            @Override
            public BigDecimal frete(Map<String, Integer> itens) {
                mapaDevolvido.clear();
                mapaDevolvido.put("LEI-0001", new BigDecimal("999.00"));
                return BigDecimal.ZERO;
            }

            @Override
            public String comprar(Map<String, Integer> itens, Map<String, BigDecimal> precosUnitarios) {
                captura.precosNaCompra = precosUnitarios;
                return "P-INFLA";
            }
        };
        MercadoFake maisCaro = new MercadoFake("MaisCaro")
                .preco("LEI-0001", "10.00")
                .frete("0.00")
                .protocolo("P-CARO");

        SistemaCompras sistema = new SistemaCompras(List.of(inflador, maisCaro), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("Inflador", resultado.getMercadoVencedor());
        assertEquals(Map.of("LEI-0001", new BigDecimal("3.00")), captura.precosNaCompra);
    }
}
