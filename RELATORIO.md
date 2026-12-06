# Relatório do grupo: Compras Coletivas de Supermercado

**Grupo:** _(nome do grupo)_
**Integrantes (8):** _(nome, matrícula, @usuário no Git)_

> Este relatório é o seu roteiro para a defesa oral. Preencha com **fatos verificáveis** (hashes de commit, nomes de testes). Ele não substitui o domínio individual do código.
>
> **Regra do grupo:** cada integrante preenche **as linhas da própria frente**, com commit próprio (`docs: relatorio ...`). A coluna **Resp.** diz quem é o dono de cada linha. A divisão completa está em [CONTRIBUTING.md](CONTRIBUTING.md).

## 1. Visão geral da arquitetura

_Resp.: Membro 8 (consolida), com um parágrafo de cada integrante sobre a sua parte._

_Em até 10 linhas: antes (o legado) e depois (suas classes e responsabilidades). Um diagrama simples é bem-vindo._

**Antes (legado).** Tudo em `SistemaCompras.fecharRodada`: agrupar, cotar, escolher, comprar, ratear e persistir num só método. `SistemaCompras` tinha campos públicos e um contador estático sem uso; `Pedido` era montado por 9 setters e `ResultadoRodada` por campos públicos gravados de fora.

```mermaid
classDiagram
    class SistemaCompras {
        +List~Mercado~ mercados
        +PedidoRepositorio repo
        static int contador
        +receberLista(compradorId, itens)
        +fecharRodada() ResultadoRodada
    }
    class Pedido {
        +setId(id)
        +setItens(itens)
        +setTotal(total)
        ... 9 setters no total
    }
    class ResultadoRodada {
        +String mercadoVencedor
        +String protocolo
        +BigDecimal totalLote
        +List~Pedido~ pedidos
    }
    SistemaCompras --> Mercado
    SistemaCompras --> PedidoRepositorio
    SistemaCompras ..> Pedido : new + setters
    SistemaCompras ..> ResultadoRodada : grava campos
    PedidoRepositorio <|.. PedidoRepositorioJdbc
```

**Depois (o que está na `main`).** `Pedido` e `ResultadoRodada` nascem completos pelo construtor e não mudam mais. `SistemaCompras` tem os campos encapsulados, delega a lista e o lote a `ListaDeCompras` e `Lote` e a montagem de cada pedido a `montarPedido`. A cotação, a escolha do vencedor, a compra, o frete e a gravação ainda estão em linha dentro de `fecharRodada`: cada etapa sai com o seu dono.

```mermaid
classDiagram
    class SistemaCompras {
        -List~Mercado~ mercados
        -PedidoRepositorio repo
        +receberLista(compradorId, itens)
        +fecharRodada() ResultadoRodada
        -agruparLote() Lote
        -montarPedido(...) Pedido
    }
    class ListaDeCompras {
        compradorId()
        itens()
    }
    class Lote {
        agrupar(listas)$ Lote
        itens()
    }
    class Pedido {
        <<final>>
        -campos private final
        +Pedido(9 valores)
        +getters do contrato
    }
    class ResultadoRodada {
        <<final>>
        -campos private final
        +ResultadoRodada(mercado, protocolo, totalLote, pedidos)
        +getters do contrato
    }
    SistemaCompras --> ListaDeCompras
    SistemaCompras ..> Lote
    SistemaCompras --> Mercado
    SistemaCompras --> PedidoRepositorio
    SistemaCompras ..> Pedido : construtor
    SistemaCompras ..> ResultadoRodada : construtor
    PedidoRepositorio <|.. PedidoRepositorioJdbc
    PedidoRepositorioJdbc ..> Pedido : construtor
```

_`ListaDeCompras` e `Lote` são do M2 (PR #55). Ainda fora do diagrama porque não estão na `main`: `Cotador`/`Cotacao` (M3, PR #60, aberto). As etapas de total (M4), rateio (M5) e compra/persistência (M6) serão extraídas pelos respectivos donos, e o diagrama recebe cada classe quando ela entrar na `main`._

**Por área (antes → depois):**

- **M1, comprador e logs:** antes, `receberLista` aceitava qualquer `compradorId` e o `Cotador` imprimia o nome do mercado cru no `System.out`; depois, `IdentificadorDeComprador` é a barricada da RN-01 (usada também pela busca do repositório JDBC) e `LogSeguro.umaLinha` registra valores externos em uma linha pelo `java.util.logging` (RN-11).
- **M2, lista e lote:** antes, as listas eram um `Map<String, Map<String, Integer>>` público dentro de `SistemaCompras` e o lote era um `TreeMap` somado em `fecharRodada`; depois, `ListaDeCompras` só nasce validada (RN-02) a partir de uma cópia do mapa recebido, e `Lote.agrupar` soma por SKU e entrega aos mercados um mapa imutável (RN-03).
- **M3, cotação** _(rascunho, aguardando o M3)_: antes, a cotação era um laço com `catch (Throwable)` dentro de `fecharRodada`; na `main`, ela ainda está lá. O PR #60 extrai `Cotador` e `Cotacao`, e a frase final entra quando ele for mesclado.
- **M4, total e desempate:** _(a preencher pelo M4)_
- **M5, rateio e formato:** _(a preencher pelo M5)_
- **M6, compra e encerramento:** _(a preencher pelo M6)_
- **M7, persistência** _(rascunho, aguardando o M7)_: antes, `PedidoRepositorioJdbc` concatenava SQL, engolia `SQLException` com `printStackTrace` e não fechava recursos; depois, usa consultas parametrizadas, try-with-resources, uma transação por `salvar` com o autocommit restaurado e falhas como `PersistenciaException` (RN-11, RN-12).
- **M8, objetos de resultado:** antes, `Pedido` tinha 9 setters e `ResultadoRodada` campos públicos, montados de fora por `fecharRodada`; depois, os dois são finais e imutáveis, nascem completos pelo construtor e copiam as coleções (RN-12), e a montagem de cada pedido está em `SistemaCompras.montarPedido`.

## 2. Code smells e refatorações

| # | Resp. | Smell encontrado (nome do catálogo) | Onde estava | Refatoração aplicada (nome) | Teste que protegeu | Commit |
|---|---|---|---|---|---|---|
| 1 | M1 @SamuelRicardoDS | Código duplicado (*Duplicated Code*) e texto mágico: a regex da RN-01 vivia como `COMPRADOR_ID` dentro de `PedidoRepositorioJdbc`, e o `SistemaCompras` ia precisar da mesma regra; a regra do comprador não tinha dono | `PedidoRepositorioJdbc.identificadorNoFormatoExigido` | *Extract Class* `IdentificadorDeComprador` + *Move Method* (`identificadorNoFormatoExigido` vira `IdentificadorDeComprador.noFormato`) | `CompradorCaracterizacaoTest` (11 testes, criados em `b25c26a` e `3ca24a5`, verdes entre cada passo e removidos no commit que implementou a RN-01, `9c3c8bb`) e os testes do M7 da busca (`PedidoRepositorioJdbcSqlSeguroTest`, `PedidoRepositorioJdbcAtaqueTest`) | `ec19cc5` |
| 1.1 | M1 @SamuelRicardoDS | Responsabilidades misturadas: o `catch` de `receberLista` decidia o fluxo (relançar) e também formatava e gravava o log | `SistemaCompras.receberLista` | *Extract Method*: `registrarRejeicao`, o ponto único de log da entrada rejeitada | `CompradorCaracterizacaoTest` e `ReceberListaTest.cadaTipoDeRejeicaoGeraExatamenteUmWarning` | `9faff83` |
| 1.2 | M1 @SamuelRicardoDS | `System.out` como log e valor externo cru na saída: `System.out.println("erro no mercado " + mercado.nome())` | `Cotador.cotar` | A issue #2 listava a troca por `Logger` como refatoração, mas ela muda o que se observa de fora (a saída padrão deixa de receber o texto, o log passa a receber) e obrigaria a alterar o teste de caracterização, o que um `refactor:` não pode. Entrou como `feat:` da RN-11, com `java.util.logging` e `LogSeguro.umaLinha` | `SaidaPadraoCaracterizacaoTest` (`bd1a35e`, registrava o nome cru no `System.out` e nenhum log; removido no `feat:`) e `LogSeguroAtaqueTest.nomeDeMercadoHostilNaoQuebraALinhaDoLogNemVaiCruParaASaidaPadrao` | `aeeb84c` |
| 1.3 | M1 @SamuelRicardoDS | Ausência de validação na fronteira: `receberLista` guardava qualquer `compradorId` (nulo, vazio, `Ana`, `joão`, `ana\n`), que seguia para o pedido, o banco e o log | `SistemaCompras.receberLista` | Não é refatoração: virou a barricada da RN-01 (seção 4), em `IdentificadorDeComprador.validado` | `CompradorCaracterizacaoTest` (registrava o defeito) e `IdentificadorDeCompradorTest` | `9c3c8bb` |
| 1.4 | M1 @SamuelRicardoDS | Comentário que mente: o Javadoc de `receberLista` dizia que a validação do comprador ainda ia entrar | `SistemaCompras.receberLista` | Comentário corrigido no mesmo commit que implementou a RN-01, para não mentir em nenhum ponto do histórico | `IdentificadorDeCompradorTest` | `9c3c8bb` |
| 2 | M2 @PhMoraiis | Campo público mutável (*Mutable Data*): `public Map<String, Map<String, Integer>> listas`; qualquer um punha ou tirava listas sem passar por `receberLista` | `SistemaCompras` | *Encapsulate Field*: `private final`, `receberLista` vira a única porta de entrada (o lugar da validação da RN-02) | `ListaELoteCaracterizacaoTest` (8 testes, criados em `96245d6`, verdes entre cada passo e sem nenhuma alteração; 7 deles removidos depois, cada um no commit que implementou a regra: `1c92025`, `1c72040`, `2544954`, `fbcce25`) | `3271710` |
| 2.1 | M2 @PhMoraiis | Método longo (*Long Method*): `fecharRodada` com 88 linhas agrupando, cotando, comprando, calculando frete, dividindo, persistindo e limpando | `SistemaCompras.fecharRodada` | *Extract Method*: `agruparLote()` | `ListaELoteCaracterizacaoTest` (os mesmos 8 testes) | `2ad9ced` |
| 2.2 | M2 @PhMoraiis | Laço de cinco linhas com `containsKey`/`put` e duas buscas por SKU; `keySet()` + `get()` e variáveis de uma letra (`c`, `l`) | `SistemaCompras`, agrupamento do lote | *Substitute Algorithm*: `lote.merge(sku, qtd, Integer::sum)`, com `entrySet()` | `ListaELoteCaracterizacaoTest` (os mesmos 8 testes) | `c71529a` |
| 2.3 | M2 @PhMoraiis | Obsessão por primitivos (*Primitive Obsession*): a lista era um `Map<String, Map<String, Integer>>` anônimo | `SistemaCompras.listas` | *Extract Class*: `ListaDeCompras` (comprador + itens, campos `final`, sem setters) | `ListaELoteCaracterizacaoTest` (os mesmos 8 testes) | `84b385e` |
| 2.4 | M2 @PhMoraiis | Obsessão por primitivos: o lote era um `TreeMap` montado dentro de `SistemaCompras`, longe da regra de soma que o define | `SistemaCompras.agruparLote` | *Extract Class*: `Lote`, que só nasce por `Lote.agrupar(listas)` | `ListaELoteCaracterizacaoTest` (os mesmos 8 testes) | `02363ef` |
| 3 | M3 | | | | | |
| 4 | M4 | | | | | |
| 5 | M5 | | | | | |
| 6 | M6 | | | | | |
| 7 | M7 @gbevi | Nome enigmático e campo exposto: `Connection c`, visibilidade de pacote e mutável | `PedidoRepositorioJdbc` | *Rename Field* + `private final` | `PedidoRepositorioJdbcCaracterizacaoTest` (7 testes, verdes entre cada passo; arquivo removido em `e860120`/`e1bf334`/`18801e0` conforme cada RN entrou) | `d23fb7b` |
| 7.1 | M7 @gbevi | Texto mágico: 6 comandos SQL soltos no meio dos métodos | `PedidoRepositorioJdbc` | *Replace Magic Literal* (constantes nomeadas) | `PedidoRepositorioJdbcCaracterizacaoTest` (7 testes, verdes entre cada passo; arquivo removido em `e860120`/`e1bf334`/`18801e0` conforme cada RN entrou) | `85aaa97` |
| 7.2 | M7 @gbevi | Método longo e responsabilidades misturadas: `buscarPorComprador` com 26 linhas fazendo consulta, mapeamento e consulta aninhada | `PedidoRepositorioJdbc` | *Extract Method*: `criarEsquema`, `inserirPedido`, `inserirItens`, `mapearPedido`, `carregarItens` | `PedidoRepositorioJdbcCaracterizacaoTest` (7 testes, verdes entre cada passo; arquivo removido em `e860120`/`e1bf334`/`18801e0` conforme cada RN entrou) | `ef7b0d7` |
| 7.3 | M7 @gbevi | Exceção engolida: três `catch (SQLException e) { e.printStackTrace(); }` | `PedidoRepositorioJdbc` | *Replace Error Code with Exception*: `PersistenciaException` com a causa original | `PedidoRepositorioJdbcRobustezTest.falhaSqlViraPersistenciaExceptionComACausaOriginal` | `18801e0` |
| 8 | M8 | Campo público (dados expostos): 4 campos públicos gravados de fora por `fecharRodada`; `mercados` e `repo` públicos | `ResultadoRodada`, `SistemaCompras` | *Encapsulate Field* (construtor `3513ade`, migração dos chamadores `60524cc`, campos `private final`) | `ResultadoDaRodadaCaracterizacaoTest` (4 testes, só pelos getters; `c7e4af3`) | `ba01082` · `fa66bbd` |
| 8.1 | M8 | Objeto de valor mutável: `Pedido` montado por 9 setters, alterável depois de pronto | `Pedido`, `SistemaCompras.fecharRodada`, `PedidoRepositorioJdbc.mapearPedido` | *Remove Setting Method* (introduz construtor `5b0366d`, migra chamadores `60524cc`/`4d4ea81`, remove setters e torna a classe `final`) | `ResultadoDaRodadaCaracterizacaoTest` + suíte do M7 (38 testes) | `2291408` |
| 8.2 | M8 | Método longo: a montagem de cada pedido (valores, subtotal, frete, total) dentro do laço de `fecharRodada` | `SistemaCompras.fecharRodada` | *Extract Method* `montarPedido` | `ResultadoDaRodadaCaracterizacaoTest` (confere `totalLote` idêntico) | `a183afe` |
| 8.3 | M8 | Estado estático e código morto: `static int contador` incrementado e nunca lido | `SistemaCompras` | *Remove Dead Code* | `ResultadoDaRodadaCaracterizacaoTest` | `fa66bbd` |
| 8.4 | M8 | Código duplicado: as duas cópias defensivas do construtor repetiam a mesma expressão | `Pedido` | *Extract Method* `copiaNaoModificavel` | `ObjetosDevolvidosAtaqueTest` | `0e3dd35` |

_Cada integrante registra **pelo menos dois** smells/refatorações da sua área (adicione linhas abaixo da sua)._

_Nota do M2: as classes extraídas em 2.3 e 2.4 nasceram valores pela metade, de propósito. Campos `final` e sem setters, mas ainda guardando os mapas por referência, como o legado: tornar o conteúdo imutável mudaria comportamento e quebraria a caracterização. A imutabilidade do lote entrou depois como RN-03 e a cópia da lista como RN-02 (seção 3), cada uma com o seu commit `test:` vermelho._

_Nota do M7: a suíte de caracterização usada como rede de proteção acima registrava o legado como ele era, mas nem tudo nela era defeito. `naoMexeNoAutocommitENaoFechaAConexao` documentava dois comportamentos **já corretos** (o legado nunca fechava a conexão que recebia), justamente para que a refatoração não os quebrasse sem querer. Os demais testes daquele arquivo sim registravam defeito._

_Nota do M8: dois fatos que o `git log` não mostra sozinho. (1) O `60524cc` (`refactor:`) mudou a ordem das chamadas a `Mercado.nome()` num caminho de falha. O legado chamava `vencedor.nome()` antes de calcular o pedido; o construtor passou a recebê-lo depois de `precos.get(sku).doubleValue()` e de `freteLote.doubleValue()`. Quando falta o preço de um SKU ou o frete falha, a rodada continua quebrando com a mesma `NullPointerException`, mas o mercado recebe uma chamada a menos de `nome()`. Aceitamos porque é o caminho do NPE do legado, que a RN-04 (M3) e a RN-08 (M6) reescrevem, e o que se lê pelos getters não muda (`ResultadoDaRodadaCaracterizacaoTest`). (2) O `413bff1` (`test:`), além de migrar os testes para os construtores, apagou as duas caracterizações que deixariam de compilar sem setters e campos públicos: `pedidoTemSettersQueAlteramOObjetoDepoisDeCriado` e `resultadoRodadaTemCamposPublicosGravaveis`._

## 3. TDD: regra por regra

| Regra | Resp. | Teste(s) que a especificam | Commit vermelho (`test:`) | Commit verde (`feat:`/`fix:`) | Refatoração posterior |
|---|---|---|---|---|---|
| RN-01 | M1 @SamuelRicardoDS | `IdentificadorDeCompradorTest` (16 testes: aceite nos limites de 3 e 30 caracteres e com `_`, `.` e `-`; rejeição de nulo, vazio, branco, 2 e 31 caracteres, maiúscula, espaço, tabulação, quebra de linha, acento, dígitos de outros alfabetos, símbolo no início e fora do permitido; sem rastro no lote, nos pedidos e no repositório; mensagem sem o identificador; um único `WARNING` em uma linha sem o identificador) · `CompradorAtaqueTest` (10 regressões, ver seção 4) | `b4893c9` | `9c3c8bb` (remove também o `CompradorCaracterizacaoTest`, cujos 11 testes registravam o defeito) | — (`IdentificadorDeComprador` já tinha sido extraída na frente B, `ec19cc5`) |
| RN-02 | M2 @PhMoraiis (estrutura, cópia, unicidade) · M1 (mensagem e log) | `ReceberListaTest` (19 testes: SKU, quantidade, tamanho, nulos, uma lista por rodada, sem rastro, `WARNING` sem a entrada bruta; o ciclo do log, `f0f9e04`→`2c2a0c4`, entrou na frente C porque a #3 do M1 ainda não tinha PR, e o M1 completa esta linha com os testes dele: `IdentificadorDeCompradorTest.rejeicaoDoCompradorTemMensagemGenericaSemOIdentificador`, `.rejeicaoDoCompradorGeraUmWarningEmUmaLinhaSemOIdentificador`, `.compradorInvalidoComListaInvalidaGeraUmUnicoWarning`, `.cadaIdentificadorRejeitadoGeraExatamenteUmWarning`, vermelhos em `b4893c9` e verdes em `9c3c8bb`; o ponto único de log é o `catch` de `receberLista`, e as validações só lançam: `7ec5feb`, fixado por `validacaoDaListaSoLancaENaoRegistraLog`) · `ReceberListaAtaqueTest` (11 testes: cópia defensiva e mapa malicioso) | **Estrutura:** `c216cea` · `d946743` · `a61c45c` · `aea9f62` · `f0f9e04`<br>**Cópia:** `bc80526` · `8b12cc8` · `7a97a66` · `6246c56` · `a248b05`<br>**Regressões** (nasceram verdes: a propriedade já valia por construção, e mutação fora da suíte mostrou que o teste pega o defeito): `6489347` · `7ef43be` · `dd898ed` · `58d8bb5` | **Estrutura**, na mesma ordem: `c818fe3` · `2be9e78` · `1c92025` · `1c72040` · `2c2a0c4`<br>**Cópia**, na mesma ordem: `fbcce25` · `25eb744` · `4e1e79c` · `81eba13` · `d17ed69`<br>**Regressões:** não têm verde próprio | `e208e41` (*Move Method*: tamanho, SKU e quantidade saem de `SistemaCompras` para `ListaDeCompras.validada`) · `f9f8444` (*Extract Method*: `copiar` e `validar` saem de `validada`) |
| RN-03 | M2 @PhMoraiis | `LoteDaRodadaTest` (4 testes: soma por SKU entre compradores; `put`, `remove`, `clear`, `replaceAll`, `entry.setValue`, `keySet().remove` e `values().clear()` lançam `UnsupportedOperationException`; a tentativa de um mercado não chega aos demais) | `6523ab1`. Regressão da soma, que o legado já fazia: `b6198a5` | `2544954` (`Collections.unmodifiableMap` sobre o `TreeMap` que só o `Lote` referencia) | — (a classe `Lote` já tinha sido extraída na frente B, `02363ef`) |
| RN-04 | M3 | | | | |
| RN-05 | M4 | | | | |
| RN-06 | M4 | | | | |
| RN-07 | M5 | | | | |
| RN-08 | M6 | | | | |
| RN-09 | M5 | | | | |
| RN-10 | M6 | | | | |
| RN-11 | M7 @gbevi (SQL) · M1 @SamuelRicardoDS (logs) | `PedidoRepositorioJdbcSqlSeguroTest` (8 testes) · `PedidoRepositorioJdbcAtaqueTest` (injeção e log) · `LogSeguroAtaqueTest` (3 testes: nome de mercado hostil pelo contrato, login forjado no identificador e parâmetros do `LogRecord`) · `LogSeguroTest` (8 testes: texto visível literal, nulo, quebras de linha, separadores Unicode, controles de terminal, formatação invisível, corte do valor gigante sem partir par substituto) | `6b3edff` · `f03ab77` · `b174875` · `ed29c17` · `f2d5570` | `e860120` · `ac131fa` · `aeeb84c` · `70f07c4` · `6274435` | — |
| RN-12 | M8 (objetos devolvidos) · M7 @gbevi (JDBC) | M8: `ObjetosDevolvidosImutaveisTest` (5 testes) e `ObjetosDevolvidosAtaqueTest.alterarAListaUsadaParaConstruirOResultadoNaoMudaOResultado` · M7: `PedidoRepositorioJdbcRobustezTest` (12 testes) · `PedidoRepositorioJdbcAtaqueTest` (falha injetada) | M8: `f856aa9` · `3d14b7d` · `81c1b3c` · `5984090` · M7: `94a314c` · `9211290` · `d617289` | M8: `100ce29` · `3ae3d2e` · `4ab9290` · `b2384af` · M7: `e1bf334` · `18801e0` · `92dd26f` | M8: `0e3dd35` (*Extract Method* `copiaNaoModificavel`) · M7: — |

_Nota do M8: o `5984090` pegou um defeito do próprio verde anterior. O `100ce29` devolvia a lista por `Collections.unmodifiableList`, que é só uma visão: quem guardava a lista usada na construção ainda mudava o resultado; o `b2384af` passou a copiar com `List.copyOf`. Nos ciclos da RN-12, a caracterização do legado mutável (`ObjetosDeResultadoCaracterizacaoTest`) sai no próprio commit `test:` vermelho, que declara o comportamento novo e tira o teste que o contradiz; assim o vermelho vem só do teste novo._

## 4. Defesas: técnica, lugar, ataque e teste

| Técnica defensiva | Resp. | Onde foi aplicada | Problema que evita | Teste que ataca a defesa | Custo / efeito colateral |
|---|---|---|---|---|---|
| Barricada | M1 @SamuelRicardoDS | `SistemaCompras.receberLista` → `IdentificadorDeComprador.validado`, a primeira checagem, antes da segunda lista e da lista; `PedidoRepositorioJdbc.buscarPorComprador` usa o mesmo `IdentificadorDeComprador.noFormato`. Regex ASCII sem flags, com `matches` (texto inteiro) | Identificador hostil (quebra de linha, homóglifo cirílico, caractere invisível, SQL) entrando na rodada, nos pedidos, no banco e no log; "ana" e "ANA" (ou "аna" cirílico) virando compradores distintos | `IdentificadorDeCompradorTest` (11 testes de rejeição) e `CompradorAtaqueTest.homoglifosDeOutrosAlfabetosSaoRejeitados`, `.letrasQueViramAsciiAoIgnorarCaixaSaoRejeitadas`, `.caracteresInvisiveisSaoRejeitados`, `.separadoresDeLinhaUnicodeSaoRejeitados`, `.identificadorQueSoComecaOuSoTerminaNoFormatoEhRejeitado`, `.identificadorGiganteEhRejeitadoSemTravar` (10 milhões de caracteres, limite de 2 s), `.sistemaERepositorioConcordamSobreOFormato`. As regressões nasceram verdes; conferi com mutação fora da suíte que pegam `CASE_INSENSITIVE \| UNICODE_CASE`, `UNICODE_CHARACTER_CLASS`, classes `\p{Ll}`/`\p{L}` e `lookingAt` no lugar de `matches` | Uma regex limitada (`{2,29}`) por chamada: o pior caso não depende do tamanho da entrada. Não normaliza nada: "Ana" é rejeitado, não convertido para "ana", então quem digita maiúscula recebe erro em vez de ser aceito |
| Fail fast / pré-condição | M2 @PhMoraiis | `ListaDeCompras.validada` (copiar → validar a cópia → guardar a cópia) e `SistemaCompras.receberLista`, cujo único `listas.put` só roda depois da lista inteira lida e validada; `ListaDeCompras.copiar` para de ler no 21º item | Lista aceita pela metade ou comprador "ocupado" por uma lista rejeitada; leitura sem fim de um `entrySet` hostil; pré-alocação guiada por um `size()` mentiroso (`OutOfMemoryError`) | `ReceberListaAtaqueTest.rejeicaoEmQualquerPontoDaLeituraNaoDeixaRastro` (5 ataques), `.mapaSemFimEhRejeitadoSemLerMaisDoQueVinteEUmItens` (limite de 2 s), `.mapaQueDeclaraOutroTamanhoEhAceitoPeloQueRealmenteTem` (conta 0 chamadas a `size()`) e `ReceberListaTest.cadaTipoDeRejeicaoDeixaOCompradorLivre` | A atomicidade sai de graça: é ordem de execução. Parar no 21º item custa um contador `int`, e o pior caso cai de "ilimitado" para 21 leituras. É validação na barricada, não pré-condição: mapa nulo e chave nula são entrada inválida pela RN-02 e viram `EntradaInvalidaException`, não `NullPointerException`; e não há asserção, porque tudo vem de fora e `assert` fica desligado sem `-ea`. Falha do mapa vira rejeição genérica sem a exceção original como causa, então perde-se o diagnóstico em troca de não registrar a entrada bruta |
| Asserção | M5 | | | | |
| Exceção com contexto | M6 | | | | |
| Cópia defensiva / imutabilidade | M8 | `Pedido` (classe e campos `final`; mapas copiados com `new LinkedHashMap` e devolvidos por `Collections.unmodifiableMap`) e `ResultadoRodada` (`List.copyOf`) | Quem recebe o resultado alterar pedidos, itens ou valores; quem construiu o objeto alterá-lo depois pelas coleções que passou | `ObjetosDevolvidosAtaqueTest.alterarAListaUsadaParaConstruirOResultadoNaoMudaOResultado` (vermelho com a visão `unmodifiableList`, `5984090`), `ObjetosDevolvidosImutaveisTest.alterarOsMapasUsadosParaConstruirOPedidoNaoMudaOPedido` e os ataques por `keySet`/`values`/`entrySet`/iteradores/`subList` (`8134fa2`). Os ataques e as regressões `5ab1b8c` e `680328b` nasceram verdes, porque a propriedade já valia por construção; conferimos com mutantes fora da suíte: sem o `unmodifiableMap` caem 8 testes (6 do M8, 2 do M7), `new ArrayList` no lugar de `List.copyOf` derruba 2 e `Map.copyOf` no lugar de `new LinkedHashMap` derruba 2 (1 do M8, 1 do M7) | Duas cópias por pedido montado (itens e valores), O(nº de SKUs), no máximo 20 pela RN-02; o pedido lido do banco passa por dois construtores (`mapearPedido` e `carregarItens`), ou seja, quatro cópias; e uma cópia da lista de pedidos por rodada. Efeito colateral: `new LinkedHashMap<>(m)` confia no `size()` do mapa recebido. O teste do M7 usava um mapa cujo `size()` era 0, que seria copiado vazio, em silêncio, e deixaria de provocar a falha; foi adaptado em `d06ec7c` |
| Pré-condição (fail fast) | M8 | Construtor de `Pedido`: `Objects.requireNonNull(itens, "itens")` e `(valoresPorSku, "valoresPorSku")` | Pedido montado sem mapa falhar longe da causa, com mensagem que não diz o que faltou | `ObjetosDevolvidosAtaqueTest.pedidoSemMapaDeItensOuDeValoresFalhaNaConstrucaoDizendoQualFalta` (`99ab9a2` → `cacceca`) | Nenhum relevante; lança `NullPointerException`, e não exceção de domínio, porque é defeito interno e não entrada do usuário |
| Cópia defensiva / imutabilidade (lista e lote) | M2 @PhMoraiis | Lista: `ListaDeCompras.copiar` lê o mapa recebido uma vez, pelo `entrySet`, e a cópia é o que se valida e se guarda (`fbcce25`, `25eb744`). Lote: `Lote.agrupar` entrega aos mercados `Collections.unmodifiableMap` sobre um `TreeMap` que só o `Lote` referencia (`2544954`) | Chamador que altera ou esvazia o mapa depois de `receberLista` (inclusive em outra *thread*) e muda o que foi guardado sem passar pela validação; mapa que devolve uma coisa na validação e outra na hora de guardar; mercado que altera o lote e contamina a cotação dos demais e a compra | `ReceberListaAtaqueTest.alterarOMapaDepoisDeReceberListaNaoAlteraOLoteNemOPedido`, `.esvaziarOMapaDepoisDeReceberListaNaoEsvaziaOLote`, `.mapaQueMudaACadaIteracaoGuardaExatamenteOQueFoiValidado`, `.entradaQueMudaACadaLeituraGuardaExatamenteOQueFoiValidado`; `LoteDaRodadaTest.todaFormaDeAlterarOLoteLancaUnsupportedOperationException` (7 formas de mutação) e `.alteracaoTentadaPorUmMercadoNaoChegaAosDemais` | Uma cópia de no máximo 21 entradas por lista recebida. O lote não é copiado: a visão somente leitura basta porque ninguém mais tem o `TreeMap`, e mantém a ordem por SKU. Os mapas devolvidos em `Pedido` (RN-12) ficam com o M8 (linha acima) |
| Cópia defensiva (leitura do banco) | M7 @gbevi | `PedidoRepositorioJdbc.buscarPorComprador` e `carregarItens` | Quem recebe o resultado da busca alterar a lista ou os mapas do pedido lido | `PedidoRepositorioJdbcAtaqueTest.itensDoPedidoLidoDoBancoNaoPodemSerAlterados` e `.listaDevolvidaPelaBuscaNaoPodeSerAlterada` | Uma cópia a mais por pedido lido; irrelevante no volume de uma rodada |
| `try-with-resources` | M7 @gbevi | Os 5 pontos de `PedidoRepositorioJdbc` que abrem `Statement`, `PreparedStatement` ou `ResultSet` | Vazamento de cursores e handles do banco em qualquer caminho, inclusive o de falha | `PedidoRepositorioJdbcAtaqueTest.falhaNoPrimeiroExecuteUpdateDesfazTudoESoltaTodosOsRecursos` (ataca com `SQLException` injetada e cobra 0 recursos vazados) | Custo nenhum em tempo de execução; obriga a não guardar o recurso em campo, o que impediria reaproveitar um `PreparedStatement` entre chamadas |
| Consulta parametrizada | M7 @gbevi | Todo SQL de `PedidoRepositorioJdbc`: `INSERIR_PEDIDO`, `INSERIR_PEDIDO_ITEM` e os dois `SELECT` | Injeção de SQL: antes, um nome de mercado derrubava a tabela `pedido_item` de verdade | `PedidoRepositorioJdbcAtaqueTest.injecaoNaBuscaNaoVazaPedidoDeOutroComprador` (7 payloads) e `.injecaoNaBuscaNaoDerrubaNemAlteraOBanco` | O banco passa a receber o valor literal, então `%` e `_` deixam de ser curinga; nenhuma busca do sistema depende disso |
| Log seguro | M1 @SamuelRicardoDS | Entrada do usuário: a rejeição registra só a mensagem genérica, sem parâmetros e sem exceção anexada da exceção, num único lugar (`SistemaCompras.registrarRejeicao`); o identificador e o SKU nunca vão para o log. Valor externo: `LogSeguro.umaLinha` no nome do mercado do log de desqualificação do `Cotador`, que escapa como `\uXXXX` todo controle ISO, separador de linha ou parágrafo e caractere de formatação, e corta em 80 caracteres sem partir par substituto | *Log injection* (linha forjada com `\n`, `\r`, `\u2028`, `\u0085`), sequência ANSI que apaga a linha no terminal, inversão bidi (`\u202E`, *Trojan Source*), log inundado por um nome de megabytes, entrada bruta exposta em `System.out` | `LogSeguroAtaqueTest.nomeDeMercadoHostilNaoQuebraALinhaDoLogNemVaiCruParaASaidaPadrao`, `.loginForjadoNoIdentificadorNaoGeraLinhaForjada` (`"ana\nINFO: login ok"`), `.nemOsParametrosDoRegistroCarregamAEntradaBruta` (único teste que pega, por mutação, um `LOGGER.log(WARNING, mensagem, compradorId)`: a mensagem formatada não tem `{0}`, então o valor só aparece nos parâmetros), `LogSeguroTest` (8 testes), `CompradorAtaqueTest.ataquesAoIdentificadorGeramUmWarningEmUmaLinhaSemOPayload`, `.validacaoDoCompradorSoLancaENaoRegistraLog`, `IdentificadorDeCompradorTest.rejeicaoDoCompradorGeraUmWarningEmUmaLinhaSemOIdentificador` | O log perde fidelidade de propósito: o nome aparece escapado e cortado, e para investigar o nome exato é preciso ir ao banco (que grava literal, RN-11 do M7). Uma passada pelos pontos de código do nome por desqualificação |
| Mercado hostil (desqualificação) | M3 | | | | |
| Dinheiro sem `double` / tipo forte | M4 | | | | |

## 5. Onde NÃO aplicamos defesa (e por quê)

_Defesa em excesso também é defeito. Cite pelo menos três lugares onde o grupo decidiu **não** validar ou **não** capturar algo, com a justificativa._

| Resp. | Lugar | O que deixamos de fazer | Justificativa |
|---|---|---|---|
| M1 @SamuelRicardoDS | `SistemaCompras.registrarRejeicao` | Não passamos a mensagem da rejeição por `LogSeguro` | As mensagens de `EntradaInvalidaException` são constantes nossas e nunca carregam o valor rejeitado. Sanitizar texto que não vem de fora é defesa sem atacante; o que protege esse log é `validacaoDoCompradorSoLancaENaoRegistraLog`/`validacaoDaListaSoLancaENaoRegistraLog`, que garantem que ninguém mais registra |
| M1 @SamuelRicardoDS | `IdentificadorDeComprador.validado` | Não normalizamos o identificador (`trim`, minúsculas, NFC) antes de validar, e não usamos `assert` para o formato | Normalizar aceitaria "Ana " como "ana" e daria duas grafias ao mesmo comprador; a RN-01 manda rejeitar. E o formato vem de fora: é validação de barricada com exceção, não asserção, que fica desligada sem `-ea` |
| M3 | | (ex.: não capturar `Error`) | |
| M4 | | | |
| M6 | | | |
| M7 @gbevi | `PedidoRepositorioJdbc.salvar` e o construtor | Não validamos `pedido` nem `conexao` com `EntradaInvalidaException`: usamos `Objects.requireNonNull`, que lança `NullPointerException` | O repositório não é fronteira com o usuário, é fronteira interna. Argumento nulo aqui é defeito de quem chama (o `SistemaCompras`), não entrada hostil: é pré-condição, não barricada. Tratar como entrada inválida esconderia um bug do próprio sistema atrás de uma exceção de domínio |
| M7 @gbevi | `PedidoRepositorioJdbc.salvar`, restauração do autocommit | Não protegemos o caso de `setAutoCommit` falhar no `finally` enquanto outra exceção sobe | A exceção original se perde (semântica do Java), mas preservá-la exigiria `addSuppressed` manual e um `try/catch` aninhado a mais, num cenário em que a conexão já está inutilizável de qualquer forma. O custo em legibilidade não se paga |
| M7 @gbevi | `PedidoRepositorioJdbc.buscarPorComprador` | Não lançamos `EntradaInvalidaException` para identificador fora do formato: devolvemos lista vazia | A RN-11 permite os dois. Lista vazia não revela ao atacante se o identificador existe ou se só foi malformado, e evita que uma consulta hostil vire exceção propagada pelo sistema |
| M8 | Construtor de `Pedido` | Não usamos `Map.copyOf`, que seria uma linha só | `Map.copyOf` rejeita valor nulo, e um pedido lido do banco pode ter `valor` nulo num item (leitura tolerante do M7). A cópia com `new LinkedHashMap` aceita nulo e preserva a ordem. Travado por `ObjetosDevolvidosAtaqueTest.pedidoAceitaValorNuloComoOLidoDoBancoEContinuaProtegido`. A cópia também não é blindada contra mapa hostil (um `size()` mentiroso vira cópia vazia, o que o M2 trata em `ListaDeCompras.copiar`), porque o `Pedido` não recebe entrada externa: só mapas montados pelo próprio sistema |
| M8 | Mapas de `Pedido` e lista de `ResultadoRodada` | Não fazemos cópia profunda dos elementos | `String` e `Integer` são classes finais e imutáveis, e o próprio `Pedido` é imutável. `BigDecimal` não é `final` (uma subclasse poderia ser mutável), mas todo `BigDecimal` do `Pedido` é criado pelo sistema ou lido do banco, nunca recebido de fora. Cópia rasa basta; copiar cada elemento só gastaria memória |
| M8 | `Pedido` (campos de identificação e dinheiro) | Não validamos formato de `id`, comprador ou escala dos valores no construtor | `Pedido` é objeto interno, criado só pelo sistema e pelo repositório. A barricada fica na fronteira (`receberLista`, mercados); validar de novo dentro seria defesa em excesso e duplicaria regras de outras áreas |
| M8 | `PedidoRepositorioJdbc.carregarItens` | Não removemos o `unmodifiableMap` do M7, que ficou redundante | O `Pedido` já copia e protege, mas o embrulho é O(1) e faz parte da defesa documentada do M7 na seção 4. Remover não traria ganho |

## 6. Decisões difíceis e divergências do grupo

_Pelo menos duas decisões em que houve discordância, as alternativas e o critério usado._

- **M1 @SamuelRicardoDS, onde mora a regra do comprador.** Alternativas: validar dentro de `ListaDeCompras.validada` (M2), junto com SKU e quantidade, ou numa classe própria. Ficou em `IdentificadorDeComprador`, porque o repositório JDBC (M7) já tinha uma cópia da mesma regex para a busca e a limitação registrada pelo M7 pedia unificar. Critério: uma regra, um dono; `CompradorAtaqueTest.sistemaERepositorioConcordamSobreOFormato` impede que as duas pontas voltem a divergir.
- **M1 @SamuelRicardoDS, escapar ou remover o caractere invisível no log.** Remover deixaria o log "limpo", mas esconderia que o mercado mandou lixo e juntaria "Merc\u200Bado" e "Mercado" no mesmo texto. Escapar como `\uXXXX` mantém o fato visível e numa linha só.

- **M8: `Pedido` como classe final ou como `record`.** Alternativas: (a) `record`, mais curto, mas
  gera os acessores `id()`, `itens()`... enquanto o contrato exige `getId()`, `getItens()`, o que
  obrigaria a escrever os getters à mão e deixaria dois acessores por campo; (b) classe `final`
  com construtor e getters. Critério: clareza para a defesa e um único jeito de ler cada campo.
  Escolhemos (b).
- **M8: até onde o M8 extrai classes de `SistemaCompras`.** Alternativas: (a) extrair agora
  `Comprador`, `Rateio` e `Persistidor`; (b) fazer só a parte dos objetos de resultado e deixar
  cada etapa para o seu dono. Com os PRs do M2 e do M3 abertos no mesmo arquivo e M4/M5/M6 ainda
  sem começar, (a) invadiria áreas e geraria conflito de merge. Critério: cada membro precisa
  defender a própria extração. Escolhemos (b) (`montarPedido` e o diagrama da seção 1).

## 7. Limitações conhecidas

_O que o sistema ainda não protege. Honestidade vale ponto na defesa. Cada integrante adiciona pelo menos uma limitação da sua área._

- **M1 @SamuelRicardoDS:** O `LogSeguro` só é usado onde hoje se registra valor externo (nome do mercado no `Cotador`); não há verificação automática de que um log novo com valor externo (por exemplo, o protocolo devolvido por `comprar`, do M6) passe por ele. Segundo: o #67 (M3) reescreveu o log de desqualificação; na mescla com a `main` (`db7efa6`) o `registrarDesqualificacao` passou a usar `LogSeguro.umaLinha(nome)`, e o `LogSeguroAtaqueTest` falha se alguém voltar a registrar o nome cru. Terceiro: os homóglifos dentro do próprio ASCII (`rn` e `m`, `l` e `1`) continuam aceitos, porque estão no formato da RN-01. Quarto: o que conta como invisível segue a tabela Unicode da JVM que roda o sistema.
- **M2 @PhMoraiis:** O `SistemaCompras` não é seguro para chamadas concorrentes. A RN-02 cobre o mapa alterado em outra *thread*, e isso está defendido (o mapa é lido uma vez e a cópia é o que se valida e guarda), mas duas chamadas simultâneas a `receberLista` para o mesmo comprador fazem `containsKey` e `put` sobre um `LinkedHashMap` comum, sem sincronização: as duas podem passar pela regra de uma lista por rodada, e uma `receberLista` durante `fecharRodada` pode lançar `ConcurrentModificationException`. Não há teste para isso; um teste com *threads* reais não seria determinístico. Segundo: quando o mapa recebido falha no meio da leitura, a exceção original é descartada (não vai como causa da `EntradaInvalidaException`), porque pode trazer o SKU ou uma linha de log forjada; o preço é perder o diagnóstico. Terceiro, sobre a evidência: o vermelho do `size()` mentiroso (`7a97a66`) apareceu como `OutOfMemoryError` numa máquina com *heap* padrão de 4 GB; com *heap* maior a pré-alocação passaria, lenta. Por isso o teste também conta as chamadas a `size()` (tem de ser 0), e esse vermelho não depende da máquina. Quarto: `Pedido.getItens()` devolve a cópia interna da lista como `LinkedHashMap` mutável; ela já não é o mapa do chamador, e a imutabilidade dos objetos devolvidos (RN-12) é do M8.
- **M3:**
- **M4:**
- **M5:**
- **M6:**
- **M7:** O rollback cobre `SQLException` e `RuntimeException`, mas não `Error`: se a JVM quebrar no meio da gravação, o `finally` que restaura o autocommit confirma a escrita parcial. Não cobrimos de propósito — o enunciado manda deixar `Error` propagar, e nesse ponto a JVM já está perdida. Segundo: se `setAutoCommit` falhar no `finally` enquanto outra exceção está subindo, a exceção original se perde (semântica do Java); não protegi porque exigiria `addSuppressed` manual num cenário em que a conexão já está inutilizável. Terceiro: a regex da RN-01 está duplicada no repositório e na área do M1, e vale unificar. Quarto: com o autocommit original em `false`, o `commit()` e o `rollback()` de `salvar` atingem também o trabalho pendente do chamador na mesma conexão — o repositório não tem como isolar a própria transação sem uma segunda conexão, que o contrato não oferece; um `Savepoint` resolveria o lado do rollback. Quinto: `salvar` agora lança `PersistenciaException` em vez de engolir a falha (RN-12), então uma falha de banco aborta `fecharRodada` inteira — a RN-10 exige o contrário, e isso depende do M6.
- **M8:** O `Pedido` não verifica a própria invariante `total = subtotal + frete`. Enquanto o cálculo da rodada usar `double` e arredondar em pontos diferentes (legado, área do M5/RN-07 e RN-09), a soma pode divergir em 1 centavo, e uma asserção quebraria a rodada com `-ea`. Registrei isso para o M5 na #24: a invariante pode entrar quando o rateio estiver em `BigDecimal`. Além disso, o construtor tem 9 parâmetros (*Long Parameter List*): aceitamos o cheiro porque só o sistema e o repositório constroem `Pedido`, e um *Parameter Object* ou *Builder* acrescentaria classes sem ganho real. Terceiro: `SistemaCompras` guarda por referência a lista de mercados recebida no construtor, então um `clear()` ou `add(...)` feito pelo chamador antes de `fecharRodada` muda a rodada. Não copiamos porque não é RN explícita e `List.copyOf` lançaria `NullPointerException` com um mercado nulo, o que muda o caminho do M3 e do M6; fica para combinar com eles. Quarto: `AmbienteDeTesteTest` é rede contra descuido (rodar sem `-ea`, esvaziar o `ContratoApiTest`), não contra má-fé: quem apaga o teste de contrato de propósito também apaga esse.

## 8. Quem fez o quê

_Cada integrante preenche a **própria** linha._

| Integrante | Frente | Principais contribuições (commits, testes, partes do código) |
|---|---|---|
| M1 @SamuelRicardoDS | Entrada: comprador, mensagens e logs | Levei a RN-01 e a parte de logs da RN-11 pelas 4 frentes (issues #1 a #5). Caracterização: `CompradorCaracterizacaoTest`, 11 testes do legado aceitando qualquer identificador (`b25c26a`, `3ca24a5`), e `SaidaPadraoCaracterizacaoTest`, o nome do mercado cru no `System.out` (`bd1a35e`). Refatoração: `ec19cc5` (*Extract Class* `IdentificadorDeComprador`, tirando a regex duplicada do repositório JDBC) e `9faff83` (*Extract Method* `registrarRejeicao`). TDD: `b4893c9`→`9c3c8bb`. Blindagem em 3 ciclos vermelho→verde: `b174875`→`aeeb84c`, `ed29c17`→`70f07c4`, `f2d5570`→`6274435`; nasceu `LogSeguro`. 12 regressões de ataque que nasceram verdes (`5ebd8c6`, `5c003c1`), conferidas com mutação fora da suíte. 37 testes da área na árvore. |
| M2 @PhMoraiis | Lista de compras e lote | Levei a RN-02 e a RN-03 pelas 4 frentes (issues #6 a #9, PRs #54 a #57). Caracterização: `ListaELoteCaracterizacaoTest`, 8 testes sobre os dublês do #36 (`96245d6`). Refatoração: `3271710`, `2ad9ced`, `c71529a`, `84b385e`, `02363ef`; nasceram `ListaDeCompras` e `Lote`. TDD em 6 ciclos vermelho→verde: `c216cea`→`c818fe3`, `d946743`→`2be9e78`, `a61c45c`→`1c92025`, `aea9f62`→`1c72040`, `f0f9e04`→`2c2a0c4`, `6523ab1`→`2544954`, mais `e208e41` (*Move Method*). Blindagem contra mapa malicioso em 5 ciclos: `bc80526`→`fbcce25`, `8b12cc8`→`25eb744`, `7a97a66`→`4e1e79c`, `6246c56`→`81eba13`, `a248b05`→`d17ed69`, mais `f9f8444` (*Extract Method*). 5 regressões que nasceram verdes (`6489347`, `b6198a5`, `7ef43be`, `dd898ed`, `58d8bb5`), cada uma conferida com mutação fora da suíte. Ponto único de log da rejeição documentado em `receberLista` (`7ec5feb`). 35 testes da área na árvore. |
| M3 | Cotação e mercado hostil | |
| M4 | Total, desempate e dinheiro | |
| M5 | Fracionamento e formato do resultado | |
| M6 | Compra, fail-over e encerramento | |
| M7 @gbevi | Persistência JDBC e SQL seguro | Reescrevi `PedidoRepositorioJdbc` pelas 4 frentes (issues #31 a #34, PRs #46 a #49). Caracterização: `ConexaoEspia`, dublê de `Connection` por `java.lang.reflect.Proxy` que conta recursos abertos × fechados e injeta `SQLException` no n-ésimo `executeUpdate`, e `PedidoJdbcFixture` (H2 em memória isolado por teste). Refatoração: `d23fb7b`, `85aaa97`, `ef7b0d7`. TDD de RN-11 e RN-12 em 4 ciclos vermelho→verde: `6b3edff`→`e860120`, `94a314c`→`e1bf334`, `9211290`→`18801e0`, `f03ab77`→`ac131fa`. Blindagem: `d617289`→`92dd26f`, 13 testes de ataque. 33 testes no total. |
| M8 | Infra, dublês e imutabilidade | Frente A (#36, PR #53): build no Windows (`32546f3`) e dublês do grupo: `MercadoFake` (`78ad970`, mercado configurável e hostil), `RepositorioEmMemoria` (`db4ee38`, falha injetável por comprador), `CapturaDeLog` (`5a4a189`, log no logger raiz), cada um com teste próprio. Frente B (#37, PR #61): `Pedido` e `ResultadoRodada` imutáveis por construtor (`2291408`, `ba01082`), `montarPedido` (`a183afe`), campos de `SistemaCompras` encapsulados e contador morto removido (`fa66bbd`), diagrama da seção 1 (`bd7308c`, restrito ao que está na `main` em `20d7977`). Frente C (#38, PR #62): RN-12 em 3 ciclos `f856aa9`→`100ce29`, `3d14b7d`→`3ae3d2e`, `81c1b3c`→`4ab9290`. Frente D (#39, PR #63): `List.copyOf` no resultado (`5984090`→`b2384af`), pré-condição dos mapas (`99ab9a2`→`cacceca`), ataques às visões das coleções e `AmbienteDeTesteTest` (`-ea` e `ContratoApiTest`, que precisa ter método com `@Test`: `24abb0c`). |
