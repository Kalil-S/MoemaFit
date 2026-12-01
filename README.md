# Moema Fit
![Android](https://img.shields.io/badge/Android-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-%237F52FF.svg?style=for-the-badge&logo=kotlin&logoColor=white)
![Metodologia](https://img.shields.io/badge/Metodologia-Kanban-orange?style=for-the-badge)
![Status](https://img.shields.io/badge/Status-Desenvolvido-brightgreen?style=for-the-badge)

O **Moema Fit** é um aplicativo nativo para Android, desenvolvido em Kotlin, voltado para a gestão, otimização e acompanhamento de treinos físicos na academia da **Universidade de Fortaleza (UNIFOR)**. O projeto integra Alunos (com vínculo institucional), Visitantes (comunidade externa) e Professores de Educação Física em uma plataforma digital autônoma.

---

## Sobre o projeto

O aplicativo centraliza o acesso às fichas de treino e estrutura o fluxo de prescrição de exercícios de forma independente, sem depender de integração com sistemas legados da recepção.

* **Professores** realizam o pré-cadastrado interno dos praticantes, prescrevem e editam fichas divididas em treinos (A, B e C), gerenciam aulas coletivas e acompanham feedbacks/chamados de manuntenção.
* **Alunos e Visitantes** ativam suas contas de forma autônoma via fluxo de *Primeiro Acesso*, executam treinos com cronômetro de descanso integrado, participam de aulas coletivas, reportam problemas em equipamentos e acumulam pontos em um sistema de gamificação.

---

## Funcionalidades Implementadas

### Para Alunos e Visitantes

- **Autenticação e Primeiro Acesso:** Validação de pré-cadastrado (Nome, E-mail e CPF com máscara) para criação autônoma de senha, além da opção *"Lembrar de mim"* para persistência de sessão.
- **Home e Calendário:** Visualização do *Treino do Dia*, calendário semanal (5 dias) e visão mensal com marcação de aulas coletivas e acompanhamento de sequência.
* **Ficha de Treino e Modo "Em Treino":** Consulta detalhada dos treinos A, B e C (séries, repetições, carga e descanso). Durante a execução, permite marcar séries concluídas com **cronômetro regressivo automático** para descanso.
* **Suporte Offline:** Visualização da ficha ativa e marcação de checklist sem conexão com a internet, com sincronização posterior.
* **Gamificação (Streak, Pontos e Loja Virtual):**
  * **Streak:** Contagem de dias consecutivos de treino.
  * **Pontuação:** Ganho de 2 pontos por dia de treino finalizado.
  * **Loja Virtual:** Troca de pontos por *Congelar Streak* (20 pts), *Poção 2x Pontos* (10 pts) e *Baú Misterioso* (14 pts), com controle de inventário.
* **Aulas Coletivas:** Consulta de aulas disponíveis e finalizadas em tempo real, inscrição com controle de vagas e opção de cancelamento de participação.
* **Notificações em Segundo Plano:** Alertas periódicos para novas aulas coletivas e lembretes no dia de aulas inscritas.
* **Feedbacks e Chamados de Manutenção:** Envio de avaliações (1 a 5 estrelas) após o treino ou reporte de aparelhos danificados (com seleção estruturada de equipamentos e anexo de foto).
* **Perfil e Segurança:** Edição de foto de perfil (câmera ou galeria com ajuste de enquadramento) e redefinição de senha.

### Para Professores

* **Pré-Cadastro Autônomo:** Cadastro de novos Alunos e Visitantes (Nome, CPF, E-mail e Data de nascimento) sem necessidade de definir senha inicial.
* **Busca e Perfil de Praticantes:** Pesquisa por nome ou e-mail com exibição de objetivo, peso, validade e histórico completo de fichas.
* **Gestão Completa de Fichas:** Criação, edição, exclusão e reativação de fichas divididas em Treinos A, B e C, com definição de validade e observações (encerrando automaticamente fichas ativas anteriores ao enviar uma nova).
* **Histórico de Fichas:** Consulta centralizada de todas as fichas criadas/gerenciadas pelo professor e seus respectivos status (ativa/encerrada).
* **Gestão de Aulas Coletivas:** Criação de aulas (vagas, sala, horário, descrição), visualização da lista de participantes inscritos e cancelamento com justificativa obrigatória.
* **Mural de Feedbacks:** Visualização de feedbacks e reportes de aparelhos defeituosos enviados pelos alunos, com ampliação de imagens anexadas e marcação de leitura.

## 📊 Benchmark: Moema Fit vs Mercado

Análise comparativa realizada para identificar diferenciais competitivos e lacunas de usabilidade frente às soluções consolidadas no mercado:

| Funcionalidade / Recurso | Smart Fit | Treino (Greenlife) | **Moema Fit** |
| :--- | :---: | :---: | :---: |
| **Treinos e Carga do Exercício** | ✅ | ✅ | ✅ |
| **Aulas Coletivas** | ✅ | ✅ | ✅ |
| **Treino Offline** | ✅ | ✅ | ✅ |
| **Atualização de Treino (Professor)** | ❌ | ✅ | ✅ |
| **GIF Demonstrativo de Treino** | ✅ | ✅ | ❌ |
| **Feed Social** | ✅ | ✅ | ❌ |
| **Chamar Convidados** | ✅ | ❌ | ❌ |
| **Metas Pessoais** | ❌ | ❌ | ✅ |
| **Streak e Gamificação** | ❌ | ❌ | ✅ |
| **Abrir Chamado (Aparelho Danificado)** | ❌ | ❌ | ✅ |
| **Feedback Integrado** | ❌ | ❌ | ✅ |

---

## 🛠️ Tecnologias e Metodologia

- **Linguagem:** [Kotlin](https://kotlinlang.org/)
- **Plataforma:** Android Nativo
- **IDE:** Android Studio
- **Mensageria / Notificações:** Integração com serviço em nuvem (ex.: Firebase Cloud Messaging) e verificações periódicas em segundo plano.
- **Metodologia de Desenvolvimento:** **Kanban** (fluxo organizado em *To Do*, *In Progress*, *Review/Testing* e *Done*, com limites de WIP e entregas incrementais).

## ⚙️ Como executar o projeto

### Pré-requisitos
* **Android Studio** instalado (versão mínima `2024.3.2` recomendada).
* **Android SDK** atualizado (suporte a permissões de notificação do Android  13+ e câmera/galeria).
* Emulador Android ou dispositivo físico com depuração USB ativida.

### Passo a passo

1. Clone o repositório:
  ```bash
  git clone [https://github.com/SeuUsuario/moema-fit.git](https://github.com/SeuUsuario/moema-fit.git)
  ```

---

## Implementações Futuras
Como evolução do projeto e preparação para um possível adoção institucional definitiva, estão mapeadas as seguintes melhorias:

- **Integração Institucional (SSO / Recepção):** Conexão com a base de dados acadêmica UNIFOR para validação automática de matrículas ativas e bloqueio em caso de trancamento ou inadimplência de visitantes.
- **Mídias Demonstrativas (GIFs / Vídeos):** Inclusão de animações demonstrativas para cada exercício com suporte a cache local para consulta offline.
- **Dashboard Analítico de Evolução:** Gráficos de progressão de carga, histórico de medidas corporais (IMC, percentual de gordura) e frequência mensal do praticante.
- **Expansão da Gameficação:** Ranking mensal entre praticantes, conquistas (*badges*) por metas atingidas e novos itens ou benefícios reais na loja virtual.
- **Gestão Avançada de Manutenção:** Painel dedicado ao acompanhamento do ciclo de vida dos chamados de aparelhos defeituosos (*Aberto*, *Em Manutenção*, *Concluído*) com notificação ao aluno reportou o problema.

---

## Referências

- **ANDERSON, David J.** *Kanban: Successful Evolutionary Change for Your Technology Business.* Sequim: Blue Hole Press, 2010.
- **PRESSMAN, Roger S.; MAXIM, Bruce R.** *Engenharia de Software: uma abordagem profissional.* 8. ed. Porto Alegre: AMGH, 2016.
