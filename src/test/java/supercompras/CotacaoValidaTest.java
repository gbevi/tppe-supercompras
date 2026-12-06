package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import java.util.HashMap;
import java.util.ArrayList;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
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

    @Test
    public void mercadoQueDevolveMapaDePrecosNuloEhDesqualificado() {
        Mercado mapaNulo = new Mercado() {
            @Override
            public String nome() {
                return "MapaNulo";
            }

            @Override
            public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens) {
                return null;
            }

            @Override
            public BigDecimal frete(Map<String, Integer> itens) {
                return BigDecimal.ZERO;
            }

            @Override
            public String comprar(Map<String, Integer> itens, Map<String, BigDecimal> precosUnitarios) {
                return "P-NULO";
            }
        };
        MercadoFake valido = new MercadoFake("Valido")
                .preco("LEI-0001", "5.00")
                .frete("0.00")
                .protocolo("P-OK");

        SistemaCompras sistema = new SistemaCompras(List.of(mapaNulo, valido), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("Valido", resultado.getMercadoVencedor());
        assertEquals(1, valido.chamadasComprar());
    }

    @Test
    public void mercadoComSkuAusenteNaCotacaoEhDesqualificado() {
        MercadoFake incompleto = new MercadoFake("Incompleto")
                .preco("LEI-0001", "1.00")
                .frete("0.00")
                .protocolo("P-INC");
        MercadoFake valido = new MercadoFake("Valido")
                .preco("LEI-0001", "5.00")
                .preco("ARR-0001", "10.00")
                .frete("0.00")
                .protocolo("P-OK");

        SistemaCompras sistema = new SistemaCompras(List.of(incompleto, valido), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1, "ARR-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("Valido", resultado.getMercadoVencedor());
        assertEquals(0, incompleto.chamadasComprar());
        assertEquals(1, valido.chamadasComprar());
    }

    @Test
    public void mercadoComPrecoNuloParaSkuDoLoteEhDesqualificado() {
        MercadoFake precoNulo = new MercadoFake("PrecoNulo")
                .preco("LEI-0001", (BigDecimal) null)
                .frete("0.00")
                .protocolo("P-NULO");
        MercadoFake valido = new MercadoFake("Valido")
                .preco("LEI-0001", "5.00")
                .frete("0.00")
                .protocolo("P-OK");

        SistemaCompras sistema = new SistemaCompras(List.of(precoNulo, valido), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("Valido", resultado.getMercadoVencedor());
        assertEquals(0, precoNulo.chamadasComprar());
        assertEquals(1, valido.chamadasComprar());
    }

    @Test
    public void mercadoComPrecoZeroEhDesqualificado() {
        MercadoFake precoZero = new MercadoFake("PrecoZero")
                .preco("LEI-0001", "0.00")
                .frete("0.00")
                .protocolo("P-ZERO");
        MercadoFake valido = new MercadoFake("Valido")
                .preco("LEI-0001", "5.00")
                .frete("0.00")
                .protocolo("P-OK");

        SistemaCompras sistema = new SistemaCompras(List.of(precoZero, valido), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("Valido", resultado.getMercadoVencedor());
        assertEquals(0, precoZero.chamadasComprar());
        assertEquals(1, valido.chamadasComprar());
    }

    @Test
    public void mercadoComPrecoAbaixoDeUmCentavoEhDesqualificado() {
        MercadoFake abaixoDoMinimo = new MercadoFake("AbaixoMinimo")
                .preco("LEI-0001", "0.009")
                .frete("0.00")
                .protocolo("P-MIN");
        MercadoFake valido = new MercadoFake("Valido")
                .preco("LEI-0001", "5.00")
                .frete("0.00")
                .protocolo("P-OK");

        SistemaCompras sistema = new SistemaCompras(List.of(abaixoDoMinimo, valido), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("Valido", resultado.getMercadoVencedor());
        assertEquals(0, abaixoDoMinimo.chamadasComprar());
        assertEquals(1, valido.chamadasComprar());
    }

    @Test
    public void mercadoComPrecoExatamenteUmCentavoEhValido() {
        MercadoFake minimoValido = new MercadoFake("MinimoValido")
                .preco("LEI-0001", "0.01")
                .frete("0.00")
                .protocolo("P-001");
        MercadoFake maisCaro = new MercadoFake("MaisCaro")
                .preco("LEI-0001", "5.00")
                .frete("0.00")
                .protocolo("P-CARO");

        SistemaCompras sistema = new SistemaCompras(List.of(minimoValido, maisCaro), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("MinimoValido", resultado.getMercadoVencedor());
        assertEquals(1, minimoValido.chamadasComprar());
        assertEquals(0, maisCaro.chamadasComprar());
    }
@Test
    public void chavesExtrasNaCotacaoSaoIgnoradasENaoSeguemParaCompra() {
        class Captura {
            Map<String, BigDecimal> precos;
        }
        Captura captura = new Captura();

        Mercado comChavesExtras = new Mercado() {
            @Override
            public String nome() {
                return "ComExtras";
            }

            @Override
            public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens) {
                Map<String, BigDecimal> resposta = new HashMap<>();
                resposta.put("LEI-0001", new BigDecimal("2.50"));
                resposta.put("EXT-9999", new BigDecimal("-5.00"));
                resposta.put("CHAVE-LIXO", null);
                return resposta;
            }

            @Override
            public BigDecimal frete(Map<String, Integer> itens) {
                return BigDecimal.ZERO;
            }

            @Override
            public String comprar(Map<String, Integer> itens, Map<String, BigDecimal> precosUnitarios) {
                captura.precos = precosUnitarios;
                return "P-EXT";
            }
        };
        MercadoFake maisCaro = new MercadoFake("MaisCaro")
                .preco("LEI-0001", "5.00")
                .frete("0.00")
                .protocolo("P-CARO");

        SistemaCompras sistema = new SistemaCompras(List.of(comChavesExtras, maisCaro), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 2));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("ComExtras", resultado.getMercadoVencedor());
        assertEquals(Map.of("LEI-0001", new BigDecimal("2.50")), captura.precos);
    }

    @Test
    public void precoComMuitasCasasDecimaisEhAceitoSemTruncamentoNaCotacao() {
        BigDecimal precoDetalhado = new BigDecimal("2.123456789123456789");
        MercadoFake preciso = new MercadoFake("Preciso")
                .preco("LEI-0001", precoDetalhado)
                .frete("0.00")
                .protocolo("P-PREC");
        MercadoFake maisCaro = new MercadoFake("MaisCaro")
                .preco("LEI-0001", "5.00")
                .frete("0.00")
                .protocolo("P-CARO");

        SistemaCompras sistema = new SistemaCompras(List.of(preciso, maisCaro), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 2));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("Preciso", resultado.getMercadoVencedor());
        assertEquals(precoDetalhado, preciso.precosRecebidosNaCompra().get("LEI-0001"));
    }

    @Test
    public void mercadoCujoFreteLancaMercadoIndisponivelExceptionEhDesqualificado() {
        MercadoFake freteIndisponivel = new MercadoFake("FreteOff")
                .preco("LEI-0001", "1.00")
                .falhaNoFrete(new MercadoIndisponivelException("servico de frete fora do ar"))
                .protocolo("P-OFF");
        MercadoFake valido = new MercadoFake("Valido")
                .preco("LEI-0001", "5.00")
                .frete("2.00")
                .protocolo("P-OK");

        SistemaCompras sistema = new SistemaCompras(List.of(freteIndisponivel, valido), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("Valido", resultado.getMercadoVencedor());
        assertEquals(0, freteIndisponivel.chamadasComprar());
        assertEquals(1, valido.chamadasComprar());
    }

    @Test
    public void mercadoCujoFreteLancaRuntimeExceptionEhDesqualificado() {
        MercadoFake freteComErro = new MercadoFake("FreteErro")
                .preco("LEI-0001", "1.00")
                .falhaNoFrete(new IllegalStateException("falha inesperada no frete"))
                .protocolo("P-ERR");
        MercadoFake valido = new MercadoFake("Valido")
                .preco("LEI-0001", "5.00")
                .frete("2.00")
                .protocolo("P-OK");

        SistemaCompras sistema = new SistemaCompras(List.of(freteComErro, valido), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("Valido", resultado.getMercadoVencedor());
        assertEquals(0, freteComErro.chamadasComprar());
        assertEquals(1, valido.chamadasComprar());
    }

    @Test
    public void cotacaoChamaCotarPrecosUnitariosAntesDeFrete() {
        List<String> ordemVencedor = new ArrayList<>();
        Mercado vencedor = new Mercado() {
            @Override
            public String nome() {
                return "Vencedor";
            }

            @Override
            public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens) {
                ordemVencedor.add("cotar");
                return Map.of("LEI-0001", new BigDecimal("3.00"));
            }

            @Override
            public BigDecimal frete(Map<String, Integer> itens) {
                ordemVencedor.add("frete");
                return new BigDecimal("2.00");
            }

            @Override
            public String comprar(Map<String, Integer> itens, Map<String, BigDecimal> precosUnitarios) {
                ordemVencedor.add("comprar");
                return "P-VENC";
            }
        };

        List<String> ordemPerdedor = new ArrayList<>();
        Mercado perdedor = new Mercado() {
            @Override
            public String nome() {
                return "Perdedor";
            }

            @Override
            public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens) {
                ordemPerdedor.add("cotar");
                return Map.of("LEI-0001", new BigDecimal("5.00"));
            }

            @Override
            public BigDecimal frete(Map<String, Integer> itens) {
                ordemPerdedor.add("frete");
                return new BigDecimal("1.00");
            }

            @Override
            public String comprar(Map<String, Integer> itens, Map<String, BigDecimal> precosUnitarios) {
                ordemPerdedor.add("comprar");
                return "P-PERD";
            }
        };

        SistemaCompras sistema = new SistemaCompras(List.of(vencedor, perdedor), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        sistema.fecharRodada();

        assertEquals(List.of("cotar", "frete", "comprar"), ordemVencedor);
        assertEquals(List.of("cotar", "frete"), ordemPerdedor);
    }

    @Test
    public void mercadoComFreteNuloEhDesqualificado() {
        MercadoFake freteNulo = new MercadoFake("FreteNulo")
                .preco("LEI-0001", "1.00")
                .frete((BigDecimal) null)
                .protocolo("P-NULO");
        MercadoFake valido = new MercadoFake("Valido")
                .preco("LEI-0001", "5.00")
                .frete("2.00")
                .protocolo("P-OK");

        SistemaCompras sistema = new SistemaCompras(List.of(freteNulo, valido), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("Valido", resultado.getMercadoVencedor());
        assertEquals(0, freteNulo.chamadasComprar());
        assertEquals(1, valido.chamadasComprar());
    }

    @Test
    public void mercadoComFreteNegativoEhDesqualificado() {
        MercadoFake freteNegativo = new MercadoFake("FreteNegativo")
                .preco("LEI-0001", "1.00")
                .frete("-0.01")
                .protocolo("P-NEG");
        MercadoFake valido = new MercadoFake("Valido")
                .preco("LEI-0001", "5.00")
                .frete("2.00")
                .protocolo("P-OK");

        SistemaCompras sistema = new SistemaCompras(List.of(freteNegativo, valido), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("Valido", resultado.getMercadoVencedor());
        assertEquals(0, freteNegativo.chamadasComprar());
        assertEquals(1, valido.chamadasComprar());
    }

    @Test
    public void mercadoComFreteZeroEhValido() {
        MercadoFake freteZero = new MercadoFake("FreteZero")
                .preco("LEI-0001", "3.00")
                .frete("0.00")
                .protocolo("P-ZERO");
        MercadoFake maisCaro = new MercadoFake("MaisCaro")
                .preco("LEI-0001", "5.00")
                .frete("2.00")
                .protocolo("P-CARO");

        SistemaCompras sistema = new SistemaCompras(List.of(freteZero, maisCaro), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("FreteZero", resultado.getMercadoVencedor());
        assertEquals(1, freteZero.chamadasComprar());
        assertEquals(0, maisCaro.chamadasComprar());
    }

    @Test
    public void mercadoQueLancaMercadoIndisponivelExceptionAoCotarEhDesqualificadoComLog() {
        MercadoFake indisponivel = new MercadoFake("Indisponivel")
                .falhaAoCotar(new MercadoIndisponivelException("fora do ar"))
                .protocolo("P-OFF");
        MercadoFake valido = new MercadoFake("Valido")
                .preco("LEI-0001", "5.00")
                .frete("2.00")
                .protocolo("P-OK");

        SistemaCompras sistema = new SistemaCompras(List.of(indisponivel, valido), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        try (CapturaDeLog log = new CapturaDeLog()) {
            ResultadoRodada resultado = sistema.fecharRodada();

            assertEquals("Valido", resultado.getMercadoVencedor());
            assertEquals(0, indisponivel.chamadasFrete());
            assertEquals(0, indisponivel.chamadasComprar());
            assertEquals(1, valido.chamadasComprar());
            assertEquals(1, log.registrosNoMinimo(Level.WARNING).size());
            assertTrue(log.todosEmUmaLinha());
        }
    }

    @Test
    public void mercadoQueLancaRuntimeExceptionAoCotarEhDesqualificadoComLog() {
        MercadoFake instavel = new MercadoFake("Instavel")
                .falhaAoCotar(new IllegalStateException("erro inesperado"))
                .protocolo("P-ERR");
        MercadoFake valido = new MercadoFake("Valido")
                .preco("LEI-0001", "5.00")
                .frete("2.00")
                .protocolo("P-OK");

        SistemaCompras sistema = new SistemaCompras(List.of(instavel, valido), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        try (CapturaDeLog log = new CapturaDeLog()) {
            ResultadoRodada resultado = sistema.fecharRodada();

            assertEquals("Valido", resultado.getMercadoVencedor());
            assertEquals(0, instavel.chamadasFrete());
            assertEquals(0, instavel.chamadasComprar());
            assertEquals(1, valido.chamadasComprar());
            assertEquals(1, log.registrosNoMinimo(Level.WARNING).size());
            assertTrue(log.todosEmUmaLinha());
        }
    }

    @Test
    public void desqualificacoesPorNomePrecoEFreteInvalidosRegistramUmaLinhaDeLogCada() {
        MercadoFake nomeEmBranco = new MercadoFake("   ")
                .preco("LEI-0001", "1.00")
                .frete("0.00");
        MercadoFake precoInvalido = new MercadoFake("PrecoBaixo")
                .preco("LEI-0001", "0.009")
                .frete("0.00");
        MercadoFake freteNegativo = new MercadoFake("FreteNegativo")
                .preco("LEI-0001", "1.00")
                .frete("-1.00");
        MercadoFake freteComFalha = new MercadoFake("FreteComFalha")
                .preco("LEI-0001", "1.00")
                .falhaNoFrete(new MercadoIndisponivelException("timeout no frete"));
        MercadoFake valido = new MercadoFake("Valido")
                .preco("LEI-0001", "5.00")
                .frete("2.00")
                .protocolo("P-OK");

        SistemaCompras sistema = new SistemaCompras(
                List.of(nomeEmBranco, precoInvalido, freteNegativo, freteComFalha, valido),
                new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        try (CapturaDeLog log = new CapturaDeLog()) {
            ResultadoRodada resultado = sistema.fecharRodada();

            assertEquals("Valido", resultado.getMercadoVencedor());
            assertEquals(4, log.registrosNoMinimo(Level.WARNING).size());
            assertTrue(log.todosEmUmaLinha());
        }
    }
}
