# Feedback com foto (aluno → professor)

O aluno envia um feedback (assunto + texto + foto opcional do aparelho quebrado) e o
professor vê na home, na lista e nos detalhes. Tudo vai para o Firestore do projeto
`moemafit-f1f51`, sem Cloud Storage (a foto vira Base64 dentro do Firestore).

## Estrutura no Firestore
```
feedbacks/{id}                    alunoId, alunoNome, titulo, descricao, temAnexo, lido, criadoEm
feedbacks/{id}/anexos/principal   { base64: "<foto JPEG em Base64>" }
```
A foto fica numa subcoleção para a home e a lista do professor não baixarem imagens.

## Arquivos
- `FeedbackRepository.kt` / `FeedbackAdapter.kt` (pacote raiz): acesso ao Firestore, compressão da foto, item da lista.
- `fluxoaluno/FeedbackAlunoActivity.kt`: tela do aluno. Usa o aluno logado (`sessao` → `id` e `nome`).
- `fluxoprof/HomeProf.kt`: card "Feedbacks" com os 3 mais recentes em tempo real (não lidos têm a etiqueta "Novo").
- `fluxoprof/ListaFeedbacks.kt`: lista completa (RecyclerView).
- `fluxoprof/DetalhesFeedbackProf.kt`: detalhes + foto ampliável; marca como lido.

## Regras do Firestore
O login deste app lê as coleções `Professor` e `Alunos` direto do Firestore (não usa Firebase
Authentication), então as regras não podem exigir `request.auth`. O arquivo `firestore.rules`
deixa o acesso aberto, igual ao modo de teste, só que sem data de expiração.
**Só serve para o trabalho da faculdade, não para produção.** Se as regras atuais do projeto
já permitem leitura e escrita, não precisa trocar nada.
