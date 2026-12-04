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

**Depois.** `SistemaCompras` passa a orquestrar a rodada e delega cada etapa para quem é dono dela; `Pedido` e `ResultadoRodada` nascem completos pelo construtor e não mudam mais.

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
    class Cotador {
        cotarTodos(mercados, lote)
    }
    class Cotacao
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
    SistemaCompras ..> Cotador
    Cotador ..> Cotacao
    SistemaCompras --> Mercado
    SistemaCompras --> PedidoRepositorio
    SistemaCompras ..> Pedido : construtor
    SistemaCompras ..> ResultadoRodada : construtor
    PedidoRepositorio <|.. PedidoRepositorioJdbc
    PedidoRepositorioJdbc ..> Pedido : construtor
```

_`ListaDeCompras` e `Lote` são do M2 (PR #55). `Cotador`/`Cotacao` entram com o PR #60 (M3). As etapas de total (M4), rateio (M5) e compra/persistência (M6) são extraídas pelos respectivos donos._

## 2. Code smells e refatorações

| # | Resp. | Smell encontrado (nome do catálogo) | Onde estava | Refatoração aplicada (nome) | Teste que protegeu | Commit |
|---|---|---|---|---|---|---|
| 1 | M1 | | | | | |
| 2 | M2 | | | | | |
| 3 | M3 | | | | | |
| 4 | M4 | | | | | |
| 5 | M5 | | | | | |
| 6 | M6 | | | |
| M7 @gbevi | `PedidoRepositorioJdbc.salvar` e o construtor | Não validamos `pedido` nem `conexao` com `EntradaInvalidaException`: usamos `Objects.requireNonNull`, que lança `NullPointerException` | O repositório não é fronteira com o usuário, é fronteira interna. Argumento nulo aqui é defeito de quem chama (o `SistemaCompras`), não entrada hostil: é pré-condição, não barricada. Tratar como entrada inválida esconderia um bug do próprio sistema atrás de uma exceção de domínio |
| M7 @gbevi | `PedidoRepositorioJdbc.salvar`, restauração do autocommit | Não protegemos o caso de `setAutoCommit` falhar no `finally` enquanto outra exceção sobe | A exceção original se perde (semântica do Java), mas preservá-la exigiria `addSuppressed` manual e um `try/catch` aninhado a mais, num cenário em que a conexão já está inutilizável de qualquer forma. O custo em legibilidade não se paga |
| M7 @gbevi | `PedidoRepositorioJdbc.buscarPorComprador` | Não lançamos `EntradaInvalidaException` para identificador fora do formato: devolvemos lista vazia | A RN-11 permite os dois. Lista vazia não revela ao atacante se o identificador existe ou se só foi malformado, e evita que uma consulta hostil vire exceção propagada pelo sistema | | |
| 7 | M7 @gbevi | Nome enigmático e campo exposto: `Connection c`, visibilidade de pacote e mutável | `PedidoRepositorioJdbc` | *Rename Field* + `private final` | `PedidoRepositorioJdbcCaracterizacaoTest` (7 testes, verdes entre cada passo; arquivo removido em `e860120`/`e1bf334`/`18801e0` conforme cada RN entrou) | `d23fb7b` |
| 7.1 | M7 @gbevi | Texto mágico: 6 comandos SQL soltos no meio dos métodos | `PedidoRepositorioJdbc` | *Replace Magic Literal* (constantes nomeadas) | `PedidoRepositorioJdbcCaracterizacaoTest` (7 testes, verdes entre cada passo; arquivo removido em `e860120`/`e1bf334`/`18801e0` conforme cada RN entrou) | `85aaa97` |
| 7.2 | M7 @gbevi | Método longo e responsabilidades misturadas: `buscarPorComprador` com 26 linhas fazendo consulta, mapeamento e consulta aninhada | `PedidoRepositorioJdbc` | *Extract Method*: `criarEsquema`, `inserirPedido`, `inserirItens`, `mapearPedido`, `carregarItens` | `PedidoRepositorioJdbcCaracterizacaoTest` (7 testes, verdes entre cada passo; arquivo removido em `e860120`/`e1bf334`/`18801e0` conforme cada RN entrou) | `ef7b0d7` |
| 7.3 | M7 @gbevi | Exceção engolida: três `catch (SQLException e) { e.printStackTrace(); }` | `PedidoRepositorioJdbc` | *Replace Error Code with Exception*: `PersistenciaException` com a causa original | `PedidoRepositorioJdbcRobustezTest.falhaSqlViraPersistenciaExceptionComACausaOriginal` | `18801e0` |
| 8 | M8 | Campo público (dados expostos): 4 campos públicos gravados de fora por `fecharRodada`; `mercados` e `repo` públicos | `ResultadoRodada`, `SistemaCompras` | *Encapsulate Field* (construtor `3513ade`, migração dos chamadores `60524cc`, campos `private final`) | `ResultadoDaRodadaCaracterizacaoTest` (4 testes, só pelos getters; `c7e4af3`) | `ba01082` · `fa66bbd` |
| 8.1 | M8 | Objeto de valor mutável: `Pedido` montado por 9 setters, alterável depois de pronto | `Pedido`, `SistemaCompras.fecharRodada`, `PedidoRepositorioJdbc.mapearPedido` | *Remove Setting Method* (introduz construtor `5b0366d`, migra chamadores `60524cc`/`4d4ea81`, remove setters e torna a classe `final`) | `ResultadoDaRodadaCaracterizacaoTest` + suíte do M7 (33 testes) | `2291408` |
| 8.2 | M8 | Método longo: a montagem de cada pedido (valores, subtotal, frete, total) dentro do laço de `fecharRodada` | `SistemaCompras.fecharRodada` | *Extract Method* `montarPedido` | `ResultadoDaRodadaCaracterizacaoTest` (confere `totalLote` idêntico) | `a183afe` |
| 8.3 | M8 | Estado estático e código morto: `static int contador` incrementado e nunca lido | `SistemaCompras` | *Remove Dead Code* | `ResultadoDaRodadaCaracterizacaoTest` | `fa66bbd` |
| 8.4 | M8 | Código duplicado: as duas cópias defensivas do construtor repetiam a mesma expressão | `Pedido` | *Extract Method* `copiaNaoModificavel` | `ObjetosDevolvidosAtaqueTest` | `0e3dd35` |

_Cada integrante registra **pelo menos dois** smells/refatorações da sua área (adicione linhas abaixo da sua)._

_Nota do M7: a suíte de caracterização usada como rede de proteção acima registrava o legado como ele era, mas nem tudo nela era defeito. `naoMexeNoAutocommitENaoFechaAConexao` documentava dois comportamentos **já corretos** (o legado nunca fechava a conexão que recebia), justamente para que a refatoração não os quebrasse sem querer. Os demais testes daquele arquivo sim registravam defeito._

## 3. TDD: regra por regra

| Regra | Resp. | Teste(s) que a especificam | Commit vermelho (`test:`) | Commit verde (`feat:`/`fix:`) | Refatoração posterior |
|---|---|---|---|---|---|
| RN-01 | M1 | | | | |
| RN-02 | M2 (estrutura, cópia, unicidade) · M1 (mensagem e log) | | | | |
| RN-03 | M2 | | | | |
| RN-04 | M3 | | | | |
| RN-05 | M4 | | | | |
| RN-06 | M4 | | | | |
| RN-07 | M5 | | | | |
| RN-08 | M6 | | | |
| M7 @gbevi | `PedidoRepositorioJdbc.salvar` e o construtor | Não validamos `pedido` nem `conexao` com `EntradaInvalidaException`: usamos `Objects.requireNonNull`, que lança `NullPointerException` | O repositório não é fronteira com o usuário, é fronteira interna. Argumento nulo aqui é defeito de quem chama (o `SistemaCompras`), não entrada hostil: é pré-condição, não barricada. Tratar como entrada inválida esconderia um bug do próprio sistema atrás de uma exceção de domínio |
| M7 @gbevi | `PedidoRepositorioJdbc.salvar`, restauração do autocommit | Não protegemos o caso de `setAutoCommit` falhar no `finally` enquanto outra exceção sobe | A exceção original se perde (semântica do Java), mas preservá-la exigiria `addSuppressed` manual e um `try/catch` aninhado a mais, num cenário em que a conexão já está inutilizável de qualquer forma. O custo em legibilidade não se paga |
| M7 @gbevi | `PedidoRepositorioJdbc.buscarPorComprador` | Não lançamos `EntradaInvalidaException` para identificador fora do formato: devolvemos lista vazia | A RN-11 permite os dois. Lista vazia não revela ao atacante se o identificador existe ou se só foi malformado, e evita que uma consulta hostil vire exceção propagada pelo sistema | |
| RN-09 | M5 | | | | |
| RN-10 | M6 | | | |
| M7 @gbevi | `PedidoRepositorioJdbc.salvar` e o construtor | Não validamos `pedido` nem `conexao` com `EntradaInvalidaException`: usamos `Objects.requireNonNull`, que lança `NullPointerException` | O repositório não é fronteira com o usuário, é fronteira interna. Argumento nulo aqui é defeito de quem chama (o `SistemaCompras`), não entrada hostil: é pré-condição, não barricada. Tratar como entrada inválida esconderia um bug do próprio sistema atrás de uma exceção de domínio |
| M7 @gbevi | `PedidoRepositorioJdbc.salvar`, restauração do autocommit | Não protegemos o caso de `setAutoCommit` falhar no `finally` enquanto outra exceção sobe | A exceção original se perde (semântica do Java), mas preservá-la exigiria `addSuppressed` manual e um `try/catch` aninhado a mais, num cenário em que a conexão já está inutilizável de qualquer forma. O custo em legibilidade não se paga |
| M7 @gbevi | `PedidoRepositorioJdbc.buscarPorComprador` | Não lançamos `EntradaInvalidaException` para identificador fora do formato: devolvemos lista vazia | A RN-11 permite os dois. Lista vazia não revela ao atacante se o identificador existe ou se só foi malformado, e evita que uma consulta hostil vire exceção propagada pelo sistema | |
| RN-11 | M7 @gbevi (SQL) · M1 (logs) | `PedidoRepositorioJdbcSqlSeguroTest` (8 testes) · `PedidoRepositorioJdbcAtaqueTest` (injeção e log) | `6b3edff` · `f03ab77` | `e860120` · `ac131fa` | — |
| RN-12 | M8 (objetos devolvidos) · M7 @gbevi (JDBC) | M8: `ObjetosDevolvidosImutaveisTest` (5 testes) · M7: `PedidoRepositorioJdbcRobustezTest` (12 testes) · `PedidoRepositorioJdbcAtaqueTest` (falha injetada) | M8: `f856aa9` · `3d14b7d` · `81c1b3c` · M7: `94a314c` · `9211290` · `d617289` | M8: `100ce29` · `3ae3d2e` · `4ab9290` · M7: `e1bf334` · `18801e0` · `92dd26f` | M8: `0e3dd35` (*Extract Method* `copiaNaoModificavel`) · M7: — |

## 4. Defesas: técnica, lugar, ataque e teste

| Técnica defensiva | Resp. | Onde foi aplicada | Problema que evita | Teste que ataca a defesa | Custo / efeito colateral |
|---|---|---|---|---|---|
| Barricada | M1 | | | | |
| Fail fast / pré-condição | M2 | | | | |
| Asserção | M5 | | | | |
| Exceção com contexto | M6 | | | | |
| Cópia defensiva / imutabilidade | M8 | `Pedido` (classe e campos `final`; mapas copiados com `new LinkedHashMap` e devolvidos por `Collections.unmodifiableMap`) e `ResultadoRodada` (`List.copyOf`) | Quem recebe o resultado alterar pedidos, itens ou valores; quem construiu o objeto alterá-lo depois pelas coleções que passou | `ObjetosDevolvidosAtaqueTest.alterarAListaUsadaParaConstruirOResultadoNaoMudaOResultado` (vermelho com a visão `unmodifiableList`, `5984090`), `ObjetosDevolvidosImutaveisTest.alterarOsMapasUsadosParaConstruirOPedidoNaoMudaOPedido` e os ataques por `keySet`/`values`/`entrySet`/iteradores/`subList` | Uma cópia por pedido, O(nº de SKUs) (no máximo 20 pela RN-02), e uma da lista de pedidos por rodada. Efeito colateral: quem construía `Pedido` com um mapa que explode ao ser percorrido agora falha no construtor, e um teste do M7 foi adaptado (`d06ec7c`) |
| Pré-condição (fail fast) | M8 | Construtor de `Pedido`: `Objects.requireNonNull(itens, "itens")` e `(valoresPorSku, "valoresPorSku")` | Pedido montado sem mapa falhar longe da causa, com mensagem que não diz o que faltou | `ObjetosDevolvidosAtaqueTest.pedidoSemMapaDeItensOuDeValoresFalhaNaConstrucaoDizendoQualFalta` (`99ab9a2` → `cacceca`) | Nenhum relevante; lança `NullPointerException`, e não exceção de domínio, porque é defeito interno e não entrada do usuário |
| Cópia defensiva (leitura do banco) | M7 @gbevi | `PedidoRepositorioJdbc.buscarPorComprador` e `carregarItens` | Quem recebe o resultado da busca alterar a lista ou os mapas do pedido lido | `PedidoRepositorioJdbcAtaqueTest.itensDoPedidoLidoDoBancoNaoPodemSerAlterados` e `.listaDevolvidaPelaBuscaNaoPodeSerAlterada` | Uma cópia a mais por pedido lido; irrelevante no volume de uma rodada |
| `try-with-resources` | M7 @gbevi | Os 5 pontos de `PedidoRepositorioJdbc` que abrem `Statement`, `PreparedStatement` ou `ResultSet` | Vazamento de cursores e handles do banco em qualquer caminho, inclusive o de falha | `PedidoRepositorioJdbcAtaqueTest.falhaNoPrimeiroExecuteUpdateDesfazTudoESoltaTodosOsRecursos` (ataca com `SQLException` injetada e cobra 0 recursos vazados) | Custo nenhum em tempo de execução; obriga a não guardar o recurso em campo, o que impediria reaproveitar um `PreparedStatement` entre chamadas |
| Consulta parametrizada | M7 @gbevi | Todo SQL de `PedidoRepositorioJdbc`: `INSERIR_PEDIDO`, `INSERIR_PEDIDO_ITEM` e os dois `SELECT` | Injeção de SQL: antes, um nome de mercado derrubava a tabela `pedido_item` de verdade | `PedidoRepositorioJdbcAtaqueTest.injecaoNaBuscaNaoVazaPedidoDeOutroComprador` (7 payloads) e `.injecaoNaBuscaNaoDerrubaNemAlteraOBanco` | O banco passa a receber o valor literal, então `%` e `_` deixam de ser curinga; nenhuma busca do sistema depende disso |
| Log seguro | M1 | | | | |
| Mercado hostil (desqualificação) | M3 | | | | |
| Dinheiro sem `double` / tipo forte | M4 | | | | |

## 5. Onde NÃO aplicamos defesa (e por quê)

_Defesa em excesso também é defeito. Cite pelo menos três lugares onde o grupo decidiu **não** validar ou **não** capturar algo, com a justificativa._

| Resp. | Lugar | O que deixamos de fazer | Justificativa |
|---|---|---|---|
| M3 | | (ex.: não capturar `Error`) | |
| M4 | | | |
| M6 | | | |
| M7 @gbevi | `PedidoRepositorioJdbc.salvar` e o construtor | Não validamos `pedido` nem `conexao` com `EntradaInvalidaException`: usamos `Objects.requireNonNull`, que lança `NullPointerException` | O repositório não é fronteira com o usuário, é fronteira interna. Argumento nulo aqui é defeito de quem chama (o `SistemaCompras`), não entrada hostil: é pré-condição, não barricada. Tratar como entrada inválida esconderia um bug do próprio sistema atrás de uma exceção de domínio |
| M7 @gbevi | `PedidoRepositorioJdbc.salvar`, restauração do autocommit | Não protegemos o caso de `setAutoCommit` falhar no `finally` enquanto outra exceção sobe | A exceção original se perde (semântica do Java), mas preservá-la exigiria `addSuppressed` manual e um `try/catch` aninhado a mais, num cenário em que a conexão já está inutilizável de qualquer forma. O custo em legibilidade não se paga |
| M7 @gbevi | `PedidoRepositorioJdbc.buscarPorComprador` | Não lançamos `EntradaInvalidaException` para identificador fora do formato: devolvemos lista vazia | A RN-11 permite os dois. Lista vazia não revela ao atacante se o identificador existe ou se só foi malformado, e evita que uma consulta hostil vire exceção propagada pelo sistema |
| M8 | Construtor de `Pedido` | Não usamos `Map.copyOf`, que seria uma linha só | `Map.copyOf` rejeita valor nulo, e um pedido lido do banco pode ter `valor` nulo num item (leitura tolerante do M7). A cópia com `new LinkedHashMap` aceita nulo e preserva a ordem. Travado por `ObjetosDevolvidosAtaqueTest.pedidoAceitaValorNuloComoOLidoDoBancoEContinuaProtegido` |
| M8 | Mapas de `Pedido` e lista de `ResultadoRodada` | Não fazemos cópia profunda dos elementos | `String`, `Integer`, `BigDecimal` e o próprio `Pedido` já são imutáveis: cópia rasa basta. Copiar cada elemento só gastaria memória |
| M8 | `Pedido` (campos de identificação e dinheiro) | Não validamos formato de `id`, comprador ou escala dos valores no construtor | `Pedido` é objeto interno, criado só pelo sistema e pelo repositório. A barricada fica na fronteira (`receberLista`, mercados); validar de novo dentro seria defesa em excesso e duplicaria regras de outras áreas |
| M8 | `PedidoRepositorioJdbc.carregarItens` | Não removemos o `unmodifiableMap` do M7, que ficou redundante | O `Pedido` já copia e protege, mas o embrulho é O(1) e faz parte da defesa documentada do M7 na seção 4. Remover não traria ganho |

## 6. Decisões difíceis e divergências do grupo

_Pelo menos duas decisões em que houve discordância, as alternativas e o critério usado._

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

- **M1:**
- **M2:**
- **M3:**
- **M4:**
- **M5:**
- **M6:**
- **M7:** O rollback cobre `SQLException` e `RuntimeException`, mas não `Error`: se a JVM quebrar no meio da gravação, o `finally` que restaura o autocommit confirma a escrita parcial. Não cobrimos de propósito — o enunciado manda deixar `Error` propagar, e nesse ponto a JVM já está perdida. Segundo: se `setAutoCommit` falhar no `finally` enquanto outra exceção está subindo, a exceção original se perde (semântica do Java); não protegi porque exigiria `addSuppressed` manual num cenário em que a conexão já está inutilizável. Terceiro: a regex da RN-01 está duplicada no repositório e na área do M1, e vale unificar. Quarto: com o autocommit original em `false`, o `commit()` e o `rollback()` de `salvar` atingem também o trabalho pendente do chamador na mesma conexão — o repositório não tem como isolar a própria transação sem uma segunda conexão, que o contrato não oferece; um `Savepoint` resolveria o lado do rollback. Quinto: `salvar` agora lança `PersistenciaException` em vez de engolir a falha (RN-12), então uma falha de banco aborta `fecharRodada` inteira — a RN-10 exige o contrário, e isso depende do M6.
- **M8:** O `Pedido` não verifica a própria invariante `total = subtotal + frete`. Enquanto o cálculo da rodada usar `double` e arredondar em pontos diferentes (legado, área do M5/RN-07 e RN-09), a soma pode divergir em 1 centavo, e uma asserção quebraria a rodada com `-ea`. Registrei isso para o M5 na #24: a invariante pode entrar quando o rateio estiver em `BigDecimal`. Além disso, o construtor tem 9 parâmetros (*Long Parameter List*): aceitamos o cheiro porque só o sistema e o repositório constroem `Pedido`, e um *Parameter Object* ou *Builder* acrescentaria classes sem ganho real.

## 8. Quem fez o quê

_Cada integrante preenche a **própria** linha._

| Integrante | Frente | Principais contribuições (commits, testes, partes do código) |
|---|---|---|
| M1 | Entrada: comprador, mensagens e logs | |
| M2 | Lista de compras e lote | |
| M3 | Cotação e mercado hostil | |
| M4 | Total, desempate e dinheiro | |
| M5 | Fracionamento e formato do resultado | |
| M6 | Compra, fail-over e encerramento | |
| M7 @gbevi | Persistência JDBC e SQL seguro | Reescrevi `PedidoRepositorioJdbc` pelas 4 frentes (issues #31 a #34, PRs #46 a #49). Caracterização: `ConexaoEspia`, dublê de `Connection` por `java.lang.reflect.Proxy` que conta recursos abertos × fechados e injeta `SQLException` no n-ésimo `executeUpdate`, e `PedidoJdbcFixture` (H2 em memória isolado por teste). Refatoração: `d23fb7b`, `85aaa97`, `ef7b0d7`. TDD de RN-11 e RN-12 em 4 ciclos vermelho→verde: `6b3edff`→`e860120`, `94a314c`→`e1bf334`, `9211290`→`18801e0`, `f03ab77`→`ac131fa`. Blindagem: `d617289`→`92dd26f`, 13 testes de ataque. 33 testes no total. |
| M8 | Infra, dublês e imutabilidade | Frente A (#36, PR #53): build no Windows (`32546f3`) e dublês do grupo: `MercadoFake` (`78ad970`, mercado configurável e hostil), `RepositorioEmMemoria` (`db4ee38`, falha injetável por comprador), `CapturaDeLog` (`5a4a189`, log no logger raiz), cada um com teste próprio. Frente B (#37, PR #61): `Pedido` e `ResultadoRodada` imutáveis por construtor (`2291408`, `ba01082`), `montarPedido` (`a183afe`), campos de `SistemaCompras` encapsulados e contador morto removido (`fa66bbd`), diagrama da seção 1 (`bd7308c`). Frente C (#38, PR #62): RN-12 em 3 ciclos `f856aa9`→`100ce29`, `3d14b7d`→`3ae3d2e`, `81c1b3c`→`4ab9290`. Frente D (#39, PR #63): `List.copyOf` no resultado (`5984090`→`b2384af`), pré-condição dos mapas (`99ab9a2`→`cacceca`), ataques às visões das coleções e `AmbienteDeTesteTest` (`-ea` e `ContratoApiTest`). |
