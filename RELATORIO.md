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

_Nota do M2: as classes extraídas em 2.3 e 2.4 nasceram valores pela metade, de propósito. Campos `final` e sem setters, mas ainda guardando os mapas por referência, como o legado: tornar o conteúdo imutável mudaria comportamento e quebraria a caracterização. A imutabilidade do lote entrou depois como RN-03 e a cópia da lista como RN-02 (seção 3), cada uma com o seu commit `test:` vermelho._

_Nota do M7: a suíte de caracterização usada como rede de proteção acima registrava o legado como ele era, mas nem tudo nela era defeito. `naoMexeNoAutocommitENaoFechaAConexao` documentava dois comportamentos **já corretos** (o legado nunca fechava a conexão que recebia), justamente para que a refatoração não os quebrasse sem querer. Os demais testes daquele arquivo sim registravam defeito._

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
| RN-08 | M6 | | | |
| M7 @gbevi | `PedidoRepositorioJdbc.salvar` e o construtor | Não validamos `pedido` nem `conexao` com `EntradaInvalidaException`: usamos `Objects.requireNonNull`, que lança `NullPointerException` | O repositório não é fronteira com o usuário, é fronteira interna. Argumento nulo aqui é defeito de quem chama (o `SistemaCompras`), não entrada hostil: é pré-condição, não barricada. Tratar como entrada inválida esconderia um bug do próprio sistema atrás de uma exceção de domínio |
| M7 @gbevi | `PedidoRepositorioJdbc.salvar`, restauração do autocommit | Não protegemos o caso de `setAutoCommit` falhar no `finally` enquanto outra exceção sobe | A exceção original se perde (semântica do Java), mas preservá-la exigiria `addSuppressed` manual e um `try/catch` aninhado a mais, num cenário em que a conexão já está inutilizável de qualquer forma. O custo em legibilidade não se paga |
| M7 @gbevi | `PedidoRepositorioJdbc.buscarPorComprador` | Não lançamos `EntradaInvalidaException` para identificador fora do formato: devolvemos lista vazia | A RN-11 permite os dois. Lista vazia não revela ao atacante se o identificador existe ou se só foi malformado, e evita que uma consulta hostil vire exceção propagada pelo sistema | |
| RN-09 | M5 | | | | |
| RN-10 | M6 | | | |
| M7 @gbevi | `PedidoRepositorioJdbc.salvar` e o construtor | Não validamos `pedido` nem `conexao` com `EntradaInvalidaException`: usamos `Objects.requireNonNull`, que lança `NullPointerException` | O repositório não é fronteira com o usuário, é fronteira interna. Argumento nulo aqui é defeito de quem chama (o `SistemaCompras`), não entrada hostil: é pré-condição, não barricada. Tratar como entrada inválida esconderia um bug do próprio sistema atrás de uma exceção de domínio |
| M7 @gbevi | `PedidoRepositorioJdbc.salvar`, restauração do autocommit | Não protegemos o caso de `setAutoCommit` falhar no `finally` enquanto outra exceção sobe | A exceção original se perde (semântica do Java), mas preservá-la exigiria `addSuppressed` manual e um `try/catch` aninhado a mais, num cenário em que a conexão já está inutilizável de qualquer forma. O custo em legibilidade não se paga |
| M7 @gbevi | `PedidoRepositorioJdbc.buscarPorComprador` | Não lançamos `EntradaInvalidaException` para identificador fora do formato: devolvemos lista vazia | A RN-11 permite os dois. Lista vazia não revela ao atacante se o identificador existe ou se só foi malformado, e evita que uma consulta hostil vire exceção propagada pelo sistema | |
| RN-11 | M7 @gbevi (SQL) · M1 @SamuelRicardoDS (logs) | `PedidoRepositorioJdbcSqlSeguroTest` (8 testes) · `PedidoRepositorioJdbcAtaqueTest` (injeção e log) · `LogSeguroAtaqueTest` (3 testes: nome de mercado hostil pelo contrato, login forjado no identificador e parâmetros do `LogRecord`) · `LogSeguroTest` (8 testes: texto visível literal, nulo, quebras de linha, separadores Unicode, controles de terminal, formatação invisível, corte do valor gigante sem partir par substituto) | `6b3edff` · `f03ab77` · `b174875` · `ed29c17` · `f2d5570` | `e860120` · `ac131fa` · `aeeb84c` · `70f07c4` · `6274435` | — |
| RN-12 | M8 (objetos devolvidos) · M7 @gbevi (JDBC) | `PedidoRepositorioJdbcRobustezTest` (12 testes) · `PedidoRepositorioJdbcAtaqueTest` (falha injetada) | `94a314c` · `9211290` · `d617289` | `e1bf334` · `18801e0` · `92dd26f` | — |

## 4. Defesas: técnica, lugar, ataque e teste

| Técnica defensiva | Resp. | Onde foi aplicada | Problema que evita | Teste que ataca a defesa | Custo / efeito colateral |
|---|---|---|---|---|---|
| Barricada | M1 @SamuelRicardoDS | `SistemaCompras.receberLista` → `IdentificadorDeComprador.validado`, a primeira checagem, antes da segunda lista e da lista; `PedidoRepositorioJdbc.buscarPorComprador` usa o mesmo `IdentificadorDeComprador.noFormato`. Regex ASCII sem flags, com `matches` (texto inteiro) | Identificador hostil (quebra de linha, homóglifo cirílico, caractere invisível, SQL) entrando na rodada, nos pedidos, no banco e no log; "ana" e "ANA" (ou "аna" cirílico) virando compradores distintos | `IdentificadorDeCompradorTest` (11 testes de rejeição) e `CompradorAtaqueTest.homoglifosDeOutrosAlfabetosSaoRejeitados`, `.letrasQueViramAsciiAoIgnorarCaixaSaoRejeitadas`, `.caracteresInvisiveisSaoRejeitados`, `.separadoresDeLinhaUnicodeSaoRejeitados`, `.identificadorQueSoComecaOuSoTerminaNoFormatoEhRejeitado`, `.identificadorGiganteEhRejeitadoSemTravar` (10 milhões de caracteres, limite de 2 s), `.sistemaERepositorioConcordamSobreOFormato`. As regressões nasceram verdes; conferi com mutação fora da suíte que pegam `CASE_INSENSITIVE \| UNICODE_CASE`, `UNICODE_CHARACTER_CLASS`, classes `\p{Ll}`/`\p{L}` e `lookingAt` no lugar de `matches` | Uma regex limitada (`{2,29}`) por chamada: o pior caso não depende do tamanho da entrada. Não normaliza nada: "Ana" é rejeitado, não convertido para "ana", então quem digita maiúscula recebe erro em vez de ser aceito |
| Fail fast / pré-condição | M2 @PhMoraiis | `ListaDeCompras.validada` (copiar → validar a cópia → guardar a cópia) e `SistemaCompras.receberLista`, cujo único `listas.put` só roda depois da lista inteira lida e validada; `ListaDeCompras.copiar` para de ler no 21º item | Lista aceita pela metade ou comprador "ocupado" por uma lista rejeitada; leitura sem fim de um `entrySet` hostil; pré-alocação guiada por um `size()` mentiroso (`OutOfMemoryError`) | `ReceberListaAtaqueTest.rejeicaoEmQualquerPontoDaLeituraNaoDeixaRastro` (5 ataques), `.mapaSemFimEhRejeitadoSemLerMaisDoQueVinteEUmItens` (limite de 2 s), `.mapaQueDeclaraOutroTamanhoEhAceitoPeloQueRealmenteTem` (conta 0 chamadas a `size()`) e `ReceberListaTest.cadaTipoDeRejeicaoDeixaOCompradorLivre` | A atomicidade sai de graça: é ordem de execução. Parar no 21º item custa um contador `int`, e o pior caso cai de "ilimitado" para 21 leituras. É validação na barricada, não pré-condição: mapa nulo e chave nula são entrada inválida pela RN-02 e viram `EntradaInvalidaException`, não `NullPointerException`; e não há asserção, porque tudo vem de fora e `assert` fica desligado sem `-ea`. Falha do mapa vira rejeição genérica sem a exceção original como causa, então perde-se o diagnóstico em troca de não registrar a entrada bruta |
| Asserção | M5 | | | | |
| Exceção com contexto | M6 | | | | |
| Cópia defensiva / imutabilidade | M8 | | | | |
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

## 6. Decisões difíceis e divergências do grupo

_Pelo menos duas decisões em que houve discordância, as alternativas e o critério usado._

- **M1 @SamuelRicardoDS, onde mora a regra do comprador.** Alternativas: validar dentro de `ListaDeCompras.validada` (M2), junto com SKU e quantidade, ou numa classe própria. Ficou em `IdentificadorDeComprador`, porque o repositório JDBC (M7) já tinha uma cópia da mesma regex para a busca e a limitação registrada pelo M7 pedia unificar. Critério: uma regra, um dono; `CompradorAtaqueTest.sistemaERepositorioConcordamSobreOFormato` impede que as duas pontas voltem a divergir.
- **M1 @SamuelRicardoDS, escapar ou remover o caractere invisível no log.** Remover deixaria o log "limpo", mas esconderia que o mercado mandou lixo e juntaria "Merc\u200Bado" e "Mercado" no mesmo texto. Escapar como `\uXXXX` mantém o fato visível e numa linha só.

## 7. Limitações conhecidas

_O que o sistema ainda não protege. Honestidade vale ponto na defesa. Cada integrante adiciona pelo menos uma limitação da sua área._

- **M1 @SamuelRicardoDS:** O `LogSeguro` só é usado onde hoje se registra valor externo (nome do mercado no `Cotador`); não há verificação automática de que um log novo com valor externo (por exemplo, o protocolo devolvido por `comprar`, do M6) passe por ele. Segundo: a branch `m3/rn04-tdd` reescreve o log de desqualificação e, ao mesclar com a minha, o `registrarDesqualificacao` precisa trocar `nome` por `LogSeguro.umaLinha(nome)`; testei essa resolução e a suíte fica verde, e o `LogSeguroAtaqueTest` falha se ela for esquecida. Terceiro: os homóglifos dentro do próprio ASCII (`rn` e `m`, `l` e `1`) continuam aceitos, porque estão no formato da RN-01. Quarto: o que conta como invisível segue a tabela Unicode da JVM que roda o sistema.
- **M2 @PhMoraiis:** O `SistemaCompras` não é seguro para chamadas concorrentes. A RN-02 cobre o mapa alterado em outra *thread*, e isso está defendido (o mapa é lido uma vez e a cópia é o que se valida e guarda), mas duas chamadas simultâneas a `receberLista` para o mesmo comprador fazem `containsKey` e `put` sobre um `LinkedHashMap` comum, sem sincronização: as duas podem passar pela regra de uma lista por rodada, e uma `receberLista` durante `fecharRodada` pode lançar `ConcurrentModificationException`. Não há teste para isso; um teste com *threads* reais não seria determinístico. Segundo: quando o mapa recebido falha no meio da leitura, a exceção original é descartada (não vai como causa da `EntradaInvalidaException`), porque pode trazer o SKU ou uma linha de log forjada; o preço é perder o diagnóstico. Terceiro, sobre a evidência: o vermelho do `size()` mentiroso (`7a97a66`) apareceu como `OutOfMemoryError` numa máquina com *heap* padrão de 4 GB; com *heap* maior a pré-alocação passaria, lenta. Por isso o teste também conta as chamadas a `size()` (tem de ser 0), e esse vermelho não depende da máquina. Quarto: `Pedido.getItens()` devolve a cópia interna da lista como `LinkedHashMap` mutável; ela já não é o mapa do chamador, e a imutabilidade dos objetos devolvidos (RN-12) é do M8.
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
| M1 @SamuelRicardoDS | Entrada: comprador, mensagens e logs | Levei a RN-01 e a parte de logs da RN-11 pelas 4 frentes (issues #1 a #5). Caracterização: `CompradorCaracterizacaoTest`, 11 testes do legado aceitando qualquer identificador (`b25c26a`, `3ca24a5`), e `SaidaPadraoCaracterizacaoTest`, o nome do mercado cru no `System.out` (`bd1a35e`). Refatoração: `ec19cc5` (*Extract Class* `IdentificadorDeComprador`, tirando a regex duplicada do repositório JDBC) e `9faff83` (*Extract Method* `registrarRejeicao`). TDD: `b4893c9`→`9c3c8bb`. Blindagem em 3 ciclos vermelho→verde: `b174875`→`aeeb84c`, `ed29c17`→`70f07c4`, `f2d5570`→`6274435`; nasceu `LogSeguro`. 12 regressões de ataque que nasceram verdes (`5ebd8c6`, `5c003c1`), conferidas com mutação fora da suíte. 37 testes da área na árvore. |
| M2 @PhMoraiis | Lista de compras e lote | Levei a RN-02 e a RN-03 pelas 4 frentes (issues #6 a #9, PRs #54 a #57). Caracterização: `ListaELoteCaracterizacaoTest`, 8 testes sobre os dublês do #36 (`96245d6`). Refatoração: `3271710`, `2ad9ced`, `c71529a`, `84b385e`, `02363ef`; nasceram `ListaDeCompras` e `Lote`. TDD em 6 ciclos vermelho→verde: `c216cea`→`c818fe3`, `d946743`→`2be9e78`, `a61c45c`→`1c92025`, `aea9f62`→`1c72040`, `f0f9e04`→`2c2a0c4`, `6523ab1`→`2544954`, mais `e208e41` (*Move Method*). Blindagem contra mapa malicioso em 5 ciclos: `bc80526`→`fbcce25`, `8b12cc8`→`25eb744`, `7a97a66`→`4e1e79c`, `6246c56`→`81eba13`, `a248b05`→`d17ed69`, mais `f9f8444` (*Extract Method*). 5 regressões que nasceram verdes (`6489347`, `b6198a5`, `7ef43be`, `dd898ed`, `58d8bb5`), cada uma conferida com mutação fora da suíte. Ponto único de log da rejeição documentado em `receberLista` (`7ec5feb`). 35 testes da área na árvore. |
| M3 | Cotação e mercado hostil | |
| M4 | Total, desempate e dinheiro | |
| M5 | Fracionamento e formato do resultado | |
| M6 | Compra, fail-over e encerramento | |
| M7 @gbevi | Persistência JDBC e SQL seguro | Reescrevi `PedidoRepositorioJdbc` pelas 4 frentes (issues #31 a #34, PRs #46 a #49). Caracterização: `ConexaoEspia`, dublê de `Connection` por `java.lang.reflect.Proxy` que conta recursos abertos × fechados e injeta `SQLException` no n-ésimo `executeUpdate`, e `PedidoJdbcFixture` (H2 em memória isolado por teste). Refatoração: `d23fb7b`, `85aaa97`, `ef7b0d7`. TDD de RN-11 e RN-12 em 4 ciclos vermelho→verde: `6b3edff`→`e860120`, `94a314c`→`e1bf334`, `9211290`→`18801e0`, `f03ab77`→`ac131fa`. Blindagem: `d617289`→`92dd26f`, 13 testes de ataque. 33 testes no total. |
| M8 | Infra, dublês e imutabilidade | |
