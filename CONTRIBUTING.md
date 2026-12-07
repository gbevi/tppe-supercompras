# Como o grupo trabalha

O enunciado completo está no [README.md](README.md). Este arquivo define **quem faz o quê** e as regras de processo.

## Grupo: swifties

| Integrante | Matrícula | Git | Membro |
|---|---|---|---|
| Arthur Augusto Rezende da Paixão | 211031600 | @pxarthur | M5 |
| Gabriel Dantas Bevilaqua Mendes | 231038072 | @gbevi | M7 |
| Gabriel Henrique Castelo Costa | 221008051 | @GabrielCastelo-31 | M4 |
| Isaac Batista Pessoa de Moraes | 222037568 | @isaacbatista26 | M6 |
| Mayara Marques Silva | 231035731 | @maymarquee | M8 |
| Pedro Paulo Santos Almeida | 221008688 | @Pedrin0030 | M3 |
| Philipe Barbosa de Morais | 211062830 | @PhMoraiis | M2 |
| Samuel Ricardo Dias da Silva | 211031495 | @SamuelRicardoDS | M1 |

## Divisão por integrante

Cada integrante é dono de uma área e passa pelas **quatro frentes** dentro dela
(A caracterização, B refatoração, C TDD, D blindagem), além de preencher a sua parte do
[RELATORIO.md](RELATORIO.md). Assim todos conseguem defender todas as frentes.

| Membro | Área | Regras | Issues |
|---|---|---|---|
| M1 | Entrada: identificador do comprador, mensagens e logs seguros | RN-01, RN-02 (mensagem/log), RN-11 (logs) | label `membro-1` |
| M2 | Lista de compras e lote | RN-02 (estrutura, cópia, unicidade, sem rastro), RN-03 | label `membro-2` |
| M3 | Cotação e mercado hostil | RN-04 | label `membro-3` |
| M4 | Total, desempate e dinheiro em `BigDecimal` | RN-05, RN-06 | label `membro-4` |
| M5 | Fracionamento (maior resto) e formato do resultado | RN-07, RN-09 | label `membro-5` |
| M6 | Compra, fail-over e encerramento da rodada | RN-08, RN-10 | label `membro-6` |
| M7 | Persistência JDBC e SQL seguro | RN-11 (SQL), RN-12 (JDBC) | label `membro-7` |
| M8 | Infra, dublês de teste e imutabilidade | RN-12 (objetos devolvidos), build, arquitetura | label `membro-8` |

Ao entrar no grupo, troque `M1..M8` pelo seu `@usuário` no RELATORIO.md e assuma as issues do seu label.

## Regras de processo (valem nota na defesa)

* **Histórico real:** commits pequenos, nada de um commit gigante.
* **Todos commitam com autoria própria.** Programação em par: use `Co-authored-by:`.
* **Mensagens:** `test:` (teste novo), `feat:`/`fix:` (comportamento), `refactor:` (sem mudar comportamento), `docs:`.
* **Ciclo TDD visível:** para cada RN, um commit `test:` (vermelho) **antes** do `feat:`/`fix:` (verde).
* **Refatoração segura:** commits `refactor:` não alteram testes (exceto para acompanhar renomeação).
* **Contrato congelado:** rode `./test.sh` (inclui o `ContratoApiTest`) antes de todo push.
* **Branches:** `m<N>/<assunto>` (ex.: `m3/rn04-cotacao`), PR para `main` com revisão de pelo menos 1 colega de outra área. Cite a issue no PR (`Closes #N`).

## Ordem de trabalho

1. **Até 25/11:** M8 entrega dublês e build; todos escrevem testes de caracterização (frente A) e começam a refatoração (frente B).
2. **Até 02/12:** TDD de todas as RN (frente C) e testes de ataque (frente D). Rascunho do relatório.
3. **Até 06/12:** relatório completo, ensaio da apresentação.
