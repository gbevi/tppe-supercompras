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
| 8 | M8 | | | | | |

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
| RN-12 | M8 (objetos devolvidos) · M7 @gbevi (JDBC) | `PedidoRepositorioJdbcRobustezTest` (12 testes) · `PedidoRepositorioJdbcAtaqueTest` (falha injetada) | `94a314c` · `9211290` · `d617289` | `e1bf334` · `18801e0` · `92dd26f` | — |

## 4. Defesas: técnica, lugar, ataque e teste

| Técnica defensiva | Resp. | Onde foi aplicada | Problema que evita | Teste que ataca a defesa | Custo / efeito colateral |
|---|---|---|---|---|---|
| Barricada | M1 | | | | |
| Fail fast / pré-condição | M2 | | | | |
| Asserção | M5 | | | | |
| Exceção com contexto | M6 | | | | |
| Cópia defensiva / imutabilidade | M8 | | | | |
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

## 6. Decisões difíceis e divergências do grupo

_Pelo menos duas decisões em que houve discordância, as alternativas e o critério usado._

## 7. Limitações conhecidas

_O que o sistema ainda não protege. Honestidade vale ponto na defesa. Cada integrante adiciona pelo menos uma limitação da sua área._

- **M1:**
- **M2:**
- **M3:**
- **M4:**
- **M5:**
- **M6:**
- **M7:** O rollback cobre `SQLException` e `RuntimeException`, mas não `Error`: se a JVM quebrar no meio da gravação, o `finally` que restaura o autocommit confirma a escrita parcial. Não cobrimos de propósito — o enunciado manda deixar `Error` propagar, e nesse ponto a JVM já está perdida. Segundo: se `setAutoCommit` falhar no `finally` enquanto outra exceção está subindo, a exceção original se perde (semântica do Java); não protegi porque exigiria `addSuppressed` manual num cenário em que a conexão já está inutilizável. Terceiro: a regex da RN-01 está duplicada no repositório e na área do M1, e vale unificar. Quarto: com o autocommit original em `false`, o `commit()` e o `rollback()` de `salvar` atingem também o trabalho pendente do chamador na mesma conexão — o repositório não tem como isolar a própria transação sem uma segunda conexão, que o contrato não oferece; um `Savepoint` resolveria o lado do rollback. Quinto: `salvar` agora lança `PersistenciaException` em vez de engolir a falha (RN-12), então uma falha de banco aborta `fecharRodada` inteira — a RN-10 exige o contrário, e isso depende do M6.
- **M8:**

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
| M8 | Infra, dublês e imutabilidade | |
