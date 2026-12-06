package supercompras;

import static org.junit.Assert.assertEquals;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.Test;

public class CompraComFailoverTest {

    @Test
    public void tentaPorTotalEDesempataPorNomeAtePrimeiraCompraBemSucedida() {
        List<String> tentativas = new ArrayList<>();
        MercadoFake maisBarato = new MercadoFake("Mais barato")
                .preco("LEI-0001", "5.00")
                .falhaAoComprar(new MercadoIndisponivelException("fora do ar"));
        MercadoFake vencedor = new MercadoFake("B")
                .preco("LEI-0001", "6.00")
                .protocolo("P-B");
        MercadoFake empatado = new MercadoFake("a").preco("LEI-0001", "6.00");
        MercadoFake maisCaro = new MercadoFake("Mais caro").preco("LEI-0001", "7.00");

        SistemaCompras sistema = new SistemaCompras(List.of(
                new MercadoComRegistroDeTentativas(maisCaro, tentativas),
                new MercadoComRegistroDeTentativas(empatado, tentativas),
                new MercadoComRegistroDeTentativas(vencedor, tentativas),
                new MercadoComRegistroDeTentativas(maisBarato, tentativas)),
                new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals(List.of("Mais barato", "B"), tentativas);
        assertEquals("B", resultado.getMercadoVencedor());
        assertEquals("P-B", resultado.getProtocolo());
    }

    @Test
    public void tentaComprarUmaVezDeMercadoCadastradoDuasVezes() {
        MercadoFake repetido = new MercadoFake("Mais barato")
                .preco("LEI-0001", "5.00")
                .falhaAoComprar(new MercadoIndisponivelException("fora do ar"));
        MercadoFake alternativa = new MercadoFake("Alternativa")
                .preco("LEI-0001", "6.00")
                .protocolo("P-ALTERNATIVA");
        SistemaCompras sistema = new SistemaCompras(List.of(repetido, alternativa, repetido),
                new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("O mesmo mercado deve receber uma única tentativa de compra", 1, repetido.chamadasComprar());
        assertEquals(1, alternativa.chamadasComprar());
        assertEquals("P-ALTERNATIVA", resultado.getProtocolo());
    }

    @Test
    public void tentaAlternativaQuandoProtocoloEhNulo() {
        verificarCompraNaAlternativa(new MercadoFake("Mais barato").protocolo(null));
    }

    @Test
    public void tentaAlternativaQuandoProtocoloEhEmBranco() {
        verificarCompraNaAlternativa(new MercadoFake("Mais barato").protocolo("   "));
    }

    @Test
    public void tentaAlternativaQuandoMercadoLancaRuntimeException() {
        verificarCompraNaAlternativa(new MercadoFake("Mais barato")
                .falhaAoComprar(new IllegalStateException("falha na compra")));
    }

    private void verificarCompraNaAlternativa(MercadoFake maisBarato) {
        maisBarato.preco("LEI-0001", "5.00");
        MercadoFake alternativa = new MercadoFake("Alternativa")
                .preco("LEI-0001", "6.00")
                .protocolo("P-ALTERNATIVA");
        SistemaCompras sistema = new SistemaCompras(List.of(maisBarato, alternativa),
                new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals(1, maisBarato.chamadasComprar());
        assertEquals("A falha deve acionar uma tentativa no mercado alternativo", 1, alternativa.chamadasComprar());
        assertEquals("Alternativa", resultado.getMercadoVencedor());
        assertEquals("P-ALTERNATIVA", resultado.getProtocolo());
    }

    private record MercadoComRegistroDeTentativas(MercadoFake mercado, List<String> tentativas)
            implements Mercado {

        @Override
        public String nome() {
            return mercado.nome();
        }

        @Override
        public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> lote)
                throws MercadoIndisponivelException {
            return mercado.cotarPrecosUnitarios(lote);
        }

        @Override
        public BigDecimal frete(Map<String, Integer> lote) throws MercadoIndisponivelException {
            return mercado.frete(lote);
        }

        @Override
        public String comprar(Map<String, Integer> lote, Map<String, BigDecimal> precosUnitarios)
                throws MercadoIndisponivelException {
            tentativas.add(nome());
            return mercado.comprar(lote, precosUnitarios);
        }
    }
}
