package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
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

    @Test
    public void mercadoQueTentaAlterarLoteAoCotarEhDesqualificadoELotePermaneceIntacto() {
        class Contadores {
            int chamadasFrete;
            int chamadasComprar;
        }
        Contadores contadores = new Contadores();

        Mercado invasor = new Mercado() {
            @Override
            public String nome() {
                return "InvasorCotacao";
            }

            @Override
            public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens) {
                itens.put(MercadoFake.SKU_INVASOR, 999);
                return Map.of("LEI-0001", new BigDecimal("1.00"));
            }

            @Override
            public BigDecimal frete(Map<String, Integer> itens) {
                contadores.chamadasFrete++;
                return BigDecimal.ZERO;
            }

            @Override
            public String comprar(Map<String, Integer> itens, Map<String, BigDecimal> precosUnitarios) {
                contadores.chamadasComprar++;
                return "P-INV";
            }
        };
        MercadoFake valido = new MercadoFake("Valido")
                .preco("LEI-0001", "5.00")
                .frete("2.00")
                .protocolo("P-OK");

        SistemaCompras sistema = new SistemaCompras(List.of(invasor, valido), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 2));

        try (CapturaDeLog log = new CapturaDeLog()) {
            ResultadoRodada resultado = sistema.fecharRodada();

            assertEquals("Valido", resultado.getMercadoVencedor());
            assertEquals(0, contadores.chamadasFrete);
            assertEquals(0, contadores.chamadasComprar);
            assertEquals(Map.of("LEI-0001", 2), valido.loteRecebidoNaCotacao());
            assertEquals(Map.of("LEI-0001", 2), valido.loteRecebidoNaCompra());
            assertEquals(1, log.registrosNoMinimo(Level.WARNING).size());
            assertTrue(log.todosEmUmaLinha());
        }
    }

    @Test
    public void mercadoQueTentaAlterarLoteNoFreteEhDesqualificadoELotePermaneceIntacto() {
        class Contadores {
            int chamadasComprar;
        }
        Contadores contadores = new Contadores();

        Mercado invasorNoFrete = new Mercado() {
            @Override
            public String nome() {
                return "InvasorFrete";
            }

            @Override
            public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens) {
                return Map.of("LEI-0001", new BigDecimal("1.00"));
            }

            @Override
            public BigDecimal frete(Map<String, Integer> itens) {
                itens.put(MercadoFake.SKU_INVASOR, 999);
                return BigDecimal.ZERO;
            }

            @Override
            public String comprar(Map<String, Integer> itens, Map<String, BigDecimal> precosUnitarios) {
                contadores.chamadasComprar++;
                return "P-INV";
            }
        };
        MercadoFake valido = new MercadoFake("Valido")
                .preco("LEI-0001", "5.00")
                .frete("2.00")
                .protocolo("P-OK");

        SistemaCompras sistema = new SistemaCompras(List.of(invasorNoFrete, valido), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 2));

        try (CapturaDeLog log = new CapturaDeLog()) {
            ResultadoRodada resultado = sistema.fecharRodada();

            assertEquals("Valido", resultado.getMercadoVencedor());
            assertEquals(0, contadores.chamadasComprar);
            assertEquals(Map.of("LEI-0001", 2), valido.loteRecebidoNaCotacao());
            assertEquals(Map.of("LEI-0001", 2), valido.loteRecebidoNaCompra());
            assertEquals(1, log.registrosNoMinimo(Level.WARNING).size());
            assertTrue(log.todosEmUmaLinha());
        }
    }

    @Test
    public void mercadoCujoNomeLancaRuntimeExceptionEhDesqualificadoComLogESemNovasChamadas() {
        class Contadores {
            int chamadasNome;
            int chamadasCotar;
            int chamadasFrete;
            int chamadasComprar;
        }
        Contadores contadores = new Contadores();

        Mercado nomeInstavel = new Mercado() {
            @Override
            public String nome() {
                contadores.chamadasNome++;
                throw new IllegalStateException("falha ao obter nome do mercado");
            }

            @Override
            public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens) {
                contadores.chamadasCotar++;
                return Map.of("LEI-0001", new BigDecimal("1.00"));
            }

            @Override
            public BigDecimal frete(Map<String, Integer> itens) {
                contadores.chamadasFrete++;
                return BigDecimal.ZERO;
            }

            @Override
            public String comprar(Map<String, Integer> itens, Map<String, BigDecimal> precosUnitarios) {
                contadores.chamadasComprar++;
                return "P-ERR";
            }
        };
        MercadoFake valido = new MercadoFake("Valido")
                .preco("LEI-0001", "5.00")
                .frete("2.00")
                .protocolo("P-OK");

        SistemaCompras sistema = new SistemaCompras(List.of(nomeInstavel, valido), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        try (CapturaDeLog log = new CapturaDeLog()) {
            ResultadoRodada resultado = sistema.fecharRodada();

            assertEquals("Valido", resultado.getMercadoVencedor());
            assertEquals(1, contadores.chamadasNome);
            assertEquals(0, contadores.chamadasCotar);
            assertEquals(0, contadores.chamadasFrete);
            assertEquals(0, contadores.chamadasComprar);
            assertEquals(1, valido.chamadasComprar());
            assertEquals(1, log.registrosNoMinimo(Level.WARNING).size());
            assertTrue(log.todosEmUmaLinha());
        }
    }

    @Test
    public void nomeDoMercadoNaoEhRechamadoAoRegistrarFalhaNaCotacao() {
        class Contadores {
            int chamadasNome;
        }
        Contadores contadores = new Contadores();

        Mercado nomeUmaVez = new Mercado() {
            @Override
            public String nome() {
                contadores.chamadasNome++;
                if (contadores.chamadasNome > 1) {
                    throw new IllegalStateException("nome nao deve ser chamado mais de uma vez");
                }
                return "NomeUmaVez";
            }

            @Override
            public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens)
                    throws MercadoIndisponivelException {
                throw new MercadoIndisponivelException("servico indisponivel");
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

        SistemaCompras sistema = new SistemaCompras(List.of(nomeUmaVez, valido), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        try (CapturaDeLog log = new CapturaDeLog()) {
            ResultadoRodada resultado = sistema.fecharRodada();

            assertEquals("Valido", resultado.getMercadoVencedor());
            assertEquals(1, contadores.chamadasNome);
            assertEquals(1, log.registrosNoMinimo(Level.WARNING).size());
            assertTrue(log.todosEmUmaLinha());
        }
    }

    @Test
    public void nomeDoMercadoVencedorNaoEhRechamadoAposCotacao() {
        class Contadores {
            int chamadasNome;
        }
        Contadores contadores = new Contadores();

        Mercado vencedorUnico = new Mercado() {
            @Override
            public String nome() {
                contadores.chamadasNome++;
                if (contadores.chamadasNome > 1) {
                    throw new IllegalStateException("nome nao deve ser chamado mais de uma vez");
                }
                return "VencedorUnico";
            }

            @Override
            public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens) {
                return Map.of("LEI-0001", new BigDecimal("2.00"));
            }

            @Override
            public BigDecimal frete(Map<String, Integer> itens) {
                return BigDecimal.ZERO;
            }

            @Override
            public String comprar(Map<String, Integer> itens, Map<String, BigDecimal> precosUnitarios) {
                return "P-UNICO";
            }
        };
        MercadoFake maisCaro = new MercadoFake("MaisCaro")
                .preco("LEI-0001", "10.00")
                .frete("0.00")
                .protocolo("P-CARO");

        SistemaCompras sistema = new SistemaCompras(List.of(vencedorUnico, maisCaro), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("VencedorUnico", resultado.getMercadoVencedor());
        assertEquals("VencedorUnico", resultado.getPedidos().get(0).getMercado());
        assertEquals(1, contadores.chamadasNome);
    }

    @Test
    public void nomeComQuebraDeLinhaCRouLFNaFalhaDeCotacaoMantemLogEmUmaLinha() {
        MercadoFake comLf = new MercadoFake("Hostil\nGRAVE: compra forjada")
                .falhaAoCotar(new MercadoIndisponivelException("erro\nsegunda linha forjada"));
        MercadoFake comCr = new MercadoFake("HostilCR\rINFO: falso")
                .preco("LEI-0001", "2.00")
                .falhaNoFrete(new RuntimeException("frete\r\nforjado"));
        MercadoFake valido = new MercadoFake("Valido")
                .preco("LEI-0001", "5.00")
                .frete("2.00")
                .protocolo("P-OK");

        SistemaCompras sistema = new SistemaCompras(List.of(comLf, comCr, valido), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        try (CapturaDeLog log = new CapturaDeLog()) {
            ResultadoRodada resultado = sistema.fecharRodada();

            assertEquals("Valido", resultado.getMercadoVencedor());
            assertEquals(2, log.registrosNoMinimo(Level.WARNING).size());
            assertTrue(log.todosEmUmaLinha());
        }
    }

    @Test
    public void nomeComQuebraDeLinhaEmCotacaoInvalidaPorPrecoOuFreteMantemLogEmUmaLinha() {
        MercadoFake precoInvalido = new MercadoFake("PrecoRuim\r\nGRAVE: injetado")
                .preco("LEI-0001", "0.00")
                .frete("1.00");
        MercadoFake freteNegativo = new MercadoFake("FreteRuim\n\rADVERTENCIA: injetado")
                .preco("LEI-0001", "3.00")
                .frete("-1.00");
        MercadoFake valido = new MercadoFake("Valido")
                .preco("LEI-0001", "5.00")
                .frete("2.00")
                .protocolo("P-OK");

        SistemaCompras sistema = new SistemaCompras(
                List.of(precoInvalido, freteNegativo, valido), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        try (CapturaDeLog log = new CapturaDeLog()) {
            ResultadoRodada resultado = sistema.fecharRodada();

            assertEquals("Valido", resultado.getMercadoVencedor());
            assertEquals(2, log.registrosNoMinimo(Level.WARNING).size());
            assertTrue(log.todosEmUmaLinha());
        }
    }
}
