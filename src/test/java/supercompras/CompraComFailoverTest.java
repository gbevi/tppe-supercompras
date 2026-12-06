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
