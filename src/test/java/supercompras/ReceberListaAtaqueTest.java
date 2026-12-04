package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.math.BigDecimal;
import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.Comparator;
import java.util.ConcurrentModificationException;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.logging.Level;

import org.junit.Test;

/**
 * RN-02, blindagem: ataques à regra "o mapa recebido não é confiável; o que foi validado é
 * exatamente o que foi guardado".
 *
 * <p>Cada teste ataca uma defesa de {@link SistemaCompras#receberLista} com um mapa que o chamador
 * altera depois, ou com uma implementação de {@code Map} maliciosa. O que foi aceito é observado
 * pelo contrato: o lote que o {@link MercadoFake} recebe e os pedidos de {@code fecharRodada}.
 */
public class ReceberListaAtaqueTest {

    private final MercadoFake mercado = new MercadoFake("Mercado A").precoPadrao("1.00").frete("10.00");
    private final SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());

    // ---------- o chamador altera o mapa depois ----------

    @Test
    public void alterarOMapaDepoisDeReceberListaNaoAlteraOLoteNemOPedido() {
        Map<String, Integer> itens = lista("LEI-0001", 2);

        sistema.receberLista("ana", itens);
        itens.put("LEI-0001", 50);
        itens.put("ARR-0002", 7);
        itens.put("lei-0666", 0);
        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("o lote é o que foi validado, não o mapa do chamador",
                lista("LEI-0001", 2), mercado.loteRecebidoNaCotacao());
        assertEquals(lista("LEI-0001", 2), resultado.getPedidos().get(0).getItens());
    }

    @Test
    public void esvaziarOMapaDepoisDeReceberListaNaoEsvaziaOLote() {
        Map<String, Integer> itens = lista("LEI-0001", 2);

        sistema.receberLista("ana", itens);
        itens.clear();
        sistema.fecharRodada();

        assertEquals(lista("LEI-0001", 2), mercado.loteRecebidoNaCotacao());
    }

    // ---------- mapa malicioso ----------

    @Test
    public void mapaQueMudaACadaIteracaoGuardaExatamenteOQueFoiValidado() {
        MapaQueMudaACadaIteracao malicioso = new MapaQueMudaACadaIteracao();

        sistema.receberLista("ana", malicioso);
        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("o lote é a leitura que foi validada",
                lista("LEI-0001", 2), mercado.loteRecebidoNaCotacao());
        assertEquals(lista("LEI-0001", 2), resultado.getPedidos().get(0).getItens());
        assertEquals("o subtotal não vem do get() mentiroso",
                0, new BigDecimal("2.00").compareTo(resultado.getPedidos().get(0).getSubtotal()));
        assertEquals("o mapa recebido é iterado uma única vez", 1, malicioso.iteracoes);
    }

    @Test
    public void entradaQueMudaACadaLeituraGuardaExatamenteOQueFoiValidado() {
        sistema.receberLista("ana", new MapaComEntradaQueMuda());
        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("chave e quantidade são lidas uma vez e é essa leitura que é validada e guardada",
                lista("LEI-0001", 2), mercado.loteRecebidoNaCotacao());
        assertEquals(lista("LEI-0001", 2), resultado.getPedidos().get(0).getItens());
    }

    // ---------- size() mentiroso ----------

    @Test
    public void mapaQueDeclaraMenosItensDoQueTemEhRejeitado() {
        MapaComSizeMentiroso mentiroso = new MapaComSizeMentiroso(1, listaComItens(21));

        assertThrows(EntradaInvalidaException.class, () -> sistema.receberLista("ana", mentiroso));
        assertEquals("o tamanho validado é o da cópia; size() não é consultado", 0, mentiroso.chamadasDeSize);
    }

    @Test
    public void mapaQueDeclaraOutroTamanhoEhAceitoPeloQueRealmenteTem() {
        for (int declarado : new int[] {Integer.MAX_VALUE, 21, 0}) {
            MercadoFake mercadoDaRodada = new MercadoFake("Mercado A").precoPadrao("1.00");
            SistemaCompras novo = new SistemaCompras(List.of(mercadoDaRodada), new RepositorioEmMemoria());
            MapaComSizeMentiroso mentiroso = new MapaComSizeMentiroso(declarado, lista("LEI-0001", 2));

            novo.receberLista("ana", mentiroso);
            novo.fecharRodada();

            assertEquals("size() = " + declarado, lista("LEI-0001", 2), mercadoDaRodada.loteRecebidoNaCotacao());
            assertEquals("size() = " + declarado + " não é consultado", 0, mentiroso.chamadasDeSize);
        }
    }

    // ---------- TreeMap ----------

    @Test
    public void treeMapQueLancaEmContainsKeyNullEhAceito() {
        Map<String, Integer> itens = new TreeMap<>();
        itens.put("LEI-0001", 2);
        itens.put("ARR-0002", 1);
        assertThrows("premissa: este TreeMap lança em containsKey(null)",
                NullPointerException.class, () -> itens.containsKey(null));

        sistema.receberLista("ana", itens);
        sistema.fecharRodada();

        Map<String, Integer> esperado = lista("ARR-0002", 1);
        esperado.put("LEI-0001", 2);
        assertEquals(esperado, mercado.loteRecebidoNaCotacao());
    }

    @Test
    public void treeMapQueAceitaChaveNulaComChaveNulaEhRejeitadoComoEntradaInvalida() {
        Map<String, Integer> itens = new TreeMap<>(Comparator.nullsFirst(Comparator.<String>naturalOrder()));
        itens.put("LEI-0001", 2);
        itens.put(null, 1);

        assertThrows(EntradaInvalidaException.class, () -> sistema.receberLista("ana", itens));
    }

    // ---------- entrySet sem fim ----------

    @Test(timeout = 2000)
    public void mapaSemFimEhRejeitadoSemLerMaisDoQueVinteEUmItens() {
        MapaSemFim semFim = new MapaSemFim();

        assertThrows(EntradaInvalidaException.class, () -> sistema.receberLista("ana", semFim));
        assertTrue("a leitura para no 21º item; leu " + semFim.lidas, semFim.lidas <= 21);
    }

    // ---------- mapa que lança no meio da leitura ----------

    private static final String SKU_ATAQUE = "XSS-0001";
    private static final String LINHA_FORJADA = "INFO: lista aceita";

    @Test
    public void mapaQueLancaNoMeioDaLeituraEhRejeitadoComMensagemGenericaESemRastro() {
        List<RuntimeException> falhas = List.of(
                new ConcurrentModificationException("alterado por outra thread: " + SKU_ATAQUE),
                new EntradaInvalidaException(SKU_ATAQUE + "\n" + LINHA_FORJADA),
                new IllegalStateException(SKU_ATAQUE));

        for (RuntimeException falha : falhas) {
            MercadoFake mercadoDaRodada = new MercadoFake("Mercado A").precoPadrao("1.00");
            SistemaCompras novo = new SistemaCompras(List.of(mercadoDaRodada), new RepositorioEmMemoria());
            novo.receberLista("bia", lista("ARR-0002", 5));
            String caso = falha.getClass().getSimpleName();

            try (CapturaDeLog log = new CapturaDeLog()) {
                EntradaInvalidaException rejeicao = assertThrows(caso, EntradaInvalidaException.class,
                        () -> novo.receberLista("ana", new MapaQueLanca(2, falha)));

                assertFalse(caso + ": mensagem sem a entrada", rejeicao.getMessage().contains(SKU_ATAQUE));
                assertEquals(caso + ": um único WARNING", 1, log.registrosNoMinimo(Level.WARNING).size());
                assertTrue(caso + ": log em uma linha", log.todosEmUmaLinha());
                assertTrue(caso + ": log sem a entrada", log.nenhumContem(SKU_ATAQUE));
                assertTrue(caso + ": log sem a linha forjada", log.nenhumContem(LINHA_FORJADA));
            }
            novo.receberLista("ana", lista("CAF-0003", 1));
            ResultadoRodada resultado = novo.fecharRodada();

            Map<String, Integer> esperado = lista("ARR-0002", 5);
            esperado.put("CAF-0003", 1);
            assertEquals(caso + ": nada do que foi lido antes da falha chega ao lote",
                    esperado, mercadoDaRodada.loteRecebidoNaCotacao());
            assertEquals(caso, 2, resultado.getPedidos().size());
        }
    }

    // ---------- atomicidade ----------

    @Test(timeout = 2000)
    public void rejeicaoEmQualquerPontoDaLeituraNaoDeixaRastro() {
        Map<String, Integer> ultimoSkuInvalido = listaComItens(19);
        ultimoSkuInvalido.put("lei-0020", 1);
        Map<String, Integer> ultimaQuantidadeInvalida = listaComItens(19);
        ultimaQuantidadeInvalida.put("LEI-0020", 1000);
        Map<String, Map<String, Integer>> ataques = new LinkedHashMap<>();
        ataques.put("size() mente para menos", new MapaComSizeMentiroso(1, listaComItens(21)));
        ataques.put("entrySet sem fim", new MapaSemFim());
        ataques.put("SKU inválido só no último item", ultimoSkuInvalido);
        ataques.put("quantidade inválida só no último item", ultimaQuantidadeInvalida);
        ataques.put("falha depois de 20 itens válidos", new MapaQueLanca(20, new IllegalStateException()));

        for (Map.Entry<String, Map<String, Integer>> ataque : ataques.entrySet()) {
            String caso = ataque.getKey();
            MercadoFake mercadoDaRodada = new MercadoFake("Mercado A").precoPadrao("1.00");
            SistemaCompras novo = new SistemaCompras(List.of(mercadoDaRodada), new RepositorioEmMemoria());
            novo.receberLista("bia", lista("ARR-0002", 5));

            assertThrows(caso, EntradaInvalidaException.class, () -> novo.receberLista("ana", ataque.getValue()));
            novo.receberLista("ana", lista("CAF-0003", 1));
            ResultadoRodada resultado = novo.fecharRodada();

            Map<String, Integer> esperado = lista("ARR-0002", 5);
            esperado.put("CAF-0003", 1);
            assertEquals(caso + ": o comprador continua livre e nada da lista rejeitada chega ao lote",
                    esperado, mercadoDaRodada.loteRecebidoNaCotacao());
            assertEquals(caso, 2, resultado.getPedidos().size());
        }
    }

    // ---------- mapas maliciosos ----------

    /** Quantidade que o mapa malicioso entrega depois da primeira leitura: fora de 1 a 999. */
    private static final int QUANTIDADE_ADULTERADA = 5000;

    /** SKU que o mapa malicioso entrega depois da primeira leitura: fora do formato. */
    private static final String SKU_ADULTERADO = "lei-0666";

    /**
     * Na primeira iteração do {@code entrySet} entrega uma lista válida; nas seguintes, uma
     * adulterada. O {@code get} mente sempre: devolve uma quantidade inválida para qualquer SKU.
     */
    private static final class MapaQueMudaACadaIteracao extends AbstractMap<String, Integer> {
        private final Map<String, Integer> honesta = lista("LEI-0001", 2);
        private final Map<String, Integer> adulterada = lista("LEI-0001", QUANTIDADE_ADULTERADA);
        int iteracoes;

        MapaQueMudaACadaIteracao() {
            adulterada.put(SKU_ADULTERADO, 1);
        }

        @Override
        public Set<Entry<String, Integer>> entrySet() {
            return new AbstractSet<>() {
                @Override
                public Iterator<Entry<String, Integer>> iterator() {
                    iteracoes++;
                    return (iteracoes == 1 ? honesta : adulterada).entrySet().iterator();
                }

                @Override
                public int size() {
                    return 1;
                }
            };
        }

        @Override
        public Integer get(Object chave) {
            return QUANTIDADE_ADULTERADA;
        }
    }

    /** Uma entrada cujas chave e quantidade são válidas na primeira leitura e inválidas depois. */
    private static final class MapaComEntradaQueMuda extends AbstractMap<String, Integer> {
        private final Entry<String, Integer> entrada = new Entry<>() {
            private int leiturasDaChave;
            private int leiturasDaQuantidade;

            @Override
            public String getKey() {
                return leiturasDaChave++ == 0 ? "LEI-0001" : SKU_ADULTERADO;
            }

            @Override
            public Integer getValue() {
                return leiturasDaQuantidade++ == 0 ? 2 : QUANTIDADE_ADULTERADA;
            }

            @Override
            public Integer setValue(Integer valor) {
                throw new UnsupportedOperationException();
            }
        };

        @Override
        public Set<Entry<String, Integer>> entrySet() {
            return new AbstractSet<>() {
                @Override
                public Iterator<Entry<String, Integer>> iterator() {
                    return List.of(entrada).iterator();
                }

                @Override
                public int size() {
                    return 1;
                }
            };
        }
    }

    /**
     * Entrega honestamente o conteúdo pelo {@code entrySet}, mas o {@code size()} (do mapa e do
     * {@code entrySet}) devolve o tamanho declarado e conta quantas vezes foi consultado.
     */
    private static final class MapaComSizeMentiroso extends AbstractMap<String, Integer> {
        private final int declarado;
        private final Map<String, Integer> conteudo;
        int chamadasDeSize;

        MapaComSizeMentiroso(int declarado, Map<String, Integer> conteudo) {
            this.declarado = declarado;
            this.conteudo = conteudo;
        }

        @Override
        public int size() {
            chamadasDeSize++;
            return declarado;
        }

        @Override
        public Set<Entry<String, Integer>> entrySet() {
            return new AbstractSet<>() {
                @Override
                public Iterator<Entry<String, Integer>> iterator() {
                    return conteudo.entrySet().iterator();
                }

                @Override
                public int size() {
                    return MapaComSizeMentiroso.this.size();
                }
            };
        }
    }

    /**
     * O iterador do {@code entrySet} nunca termina: entrega {@code LEI-0001=1} para sempre (a mesma
     * chave, então uma cópia em {@code Map} nunca passa de um item) e conta quantas entregou. O
     * {@code size()} diz que é um item só.
     */
    private static final class MapaSemFim extends AbstractMap<String, Integer> {
        int lidas;

        @Override
        public Set<Entry<String, Integer>> entrySet() {
            return new AbstractSet<>() {
                @Override
                public Iterator<Entry<String, Integer>> iterator() {
                    return new Iterator<>() {
                        @Override
                        public boolean hasNext() {
                            return true;
                        }

                        @Override
                        public Entry<String, Integer> next() {
                            lidas++;
                            return new SimpleImmutableEntry<>("LEI-0001", 1);
                        }
                    };
                }

                @Override
                public int size() {
                    return 1;
                }
            };
        }
    }

    /** Entrega {@code validas} itens válidos (LEI-0001, LEI-0002, ...) e lança a falha no seguinte. */
    private static final class MapaQueLanca extends AbstractMap<String, Integer> {
        private final int validas;
        private final RuntimeException falha;

        MapaQueLanca(int validas, RuntimeException falha) {
            this.validas = validas;
            this.falha = falha;
        }

        @Override
        public Set<Entry<String, Integer>> entrySet() {
            return new AbstractSet<>() {
                @Override
                public Iterator<Entry<String, Integer>> iterator() {
                    Iterator<Entry<String, Integer>> honesto = listaComItens(validas).entrySet().iterator();
                    return new Iterator<>() {
                        @Override
                        public boolean hasNext() {
                            return true;
                        }

                        @Override
                        public Entry<String, Integer> next() {
                            if (!honesto.hasNext()) {
                                throw falha;
                            }
                            return honesto.next();
                        }
                    };
                }

                @Override
                public int size() {
                    return validas + 1;
                }
            };
        }
    }

    // ---------- apoio ----------

    /** Lista com {@code n} itens de quantidade 1: LEI-0001, LEI-0002, ... */
    private static Map<String, Integer> listaComItens(int n) {
        Map<String, Integer> itens = new LinkedHashMap<>();
        for (int i = 1; i <= n; i++) {
            itens.put(String.format("LEI-%04d", i), 1);
        }
        return itens;
    }

    /** Lista mutável com um item (LinkedHashMap, como um chamador comum faria). */
    private static Map<String, Integer> lista(String sku, Integer quantidade) {
        Map<String, Integer> itens = new LinkedHashMap<>();
        itens.put(sku, quantidade);
        return itens;
    }
}
