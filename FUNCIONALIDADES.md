# GenoBoi / GENIA — Documento de Funcionalidades

Aplicativo Android nativo para gestão de rebanho e manejo reprodutivo de bovinos, ovinos e caprinos, com predição de prenhez por machine learning embarcado e assistente de IA sobre os dados do próprio rebanho.

| | |
|---|---|
| **Pacote** | `com.genoboi` |
| **Versão** | 1.1.0 (versionCode 2) |
| **Plataforma** | Android 8.0+ (minSdk 26), target/compile SDK 34 |
| **Linguagem** | Kotlin, Java 17 |
| **Interface** | Jetpack Compose + Material 3 |
| **Banco local** | Room / SQLite (schema version 6) |
| **Banco remoto** | Supabase (PostgreSQL + Auth) |
| **ML** | ONNX Runtime 1.26 — Random Forest, modelo local de ~14 MB |
| **IA conversacional** | Claude API (`claude-3-haiku-20240307`) |

---

## 1. Autenticação e contas

- **Cadastro de produtor** — nome completo, e-mail, senha (mín. 6 caracteres), nome da fazenda, município e estado. Cria o usuário no Supabase Auth e o perfil correspondente em `genia_produtor`.
- **Login por e-mail e senha** via Supabase Auth (GoTrue).
- **Login offline** — se o aparelho estiver sem rede, o app autentica contra o hash SHA-256 da senha guardado no Room, permitindo uso no campo sem sinal. Exige que o primeiro acesso tenha sido feito online.
- **Tradução de erros** — mensagens do Supabase são convertidas para português ("E-mail ou senha incorretos", "Este e-mail já está cadastrado", "Muitos cadastros em pouco tempo"), em vez de expor o erro técnico.
- **Logout** com limpeza da sessão e das preferências locais.

A nuvem é a fonte de verdade: ao entrar, o app limpa o banco local e o repopula com os dados do servidor, evitando divergência após troca de conta ou reinstalação.

## 2. Gestão do rebanho

- **Cadastro de animais** com identificação (nome, espécie, raça, linhagem, sexo, nascimento, fazenda), biometria (peso, escore de condição corporal de 1 a 5), tag RFID e foto.
- **Pedigree textual** — nome, raça e RFID do pai e da mãe, usados no cálculo de endogamia.
- **Atributos de matriz (fêmea)** — número de partos, abortos, dias desde o último parto, filhos nascidos, produção de leite diária.
- **Atributos de reprodutor (macho)** — qualidade seminal (escala até 5) e filhos nascidos.
- **Listagem do rebanho** com busca por nome ou raça e filtro por espécie.
- **Edição e exclusão** de animais já cadastrados.
- **Ficha individual** com todos os atributos, histórico reprodutivo e ações do animal.
- **Três espécies suportadas**, cada uma com sua própria lista de raças válidas: bovino, ovino e caprino.

## 3. Predição de prenhez por machine learning

Modelo Random Forest exportado para ONNX (`random_forest_prenhez.onnx`) que roda **inteiramente no aparelho**, sem enviar dados para servidor e sem necessidade de internet.

Recebe **15 variáveis** de um par matriz × reprodutor:

| Da matriz | Do reprodutor | Do par |
|---|---|---|
| espécie, raça | raça | parentesco / endogamia |
| idade, peso, ECC | idade, peso | |
| número de partos | qualidade seminal | |
| abortos | filhos nascidos | |
| dias desde último parto | | |
| filhos nascidos | | |

Retorna a probabilidade estimada de prenhez para aquele cruzamento específico, persistida no campo `chance_prenhez` do animal.

## 4. Simulação de cruzamento

Fluxo guiado em três etapas: **seleção da matriz → seleção do reprodutor → resultado**. Apresenta a chance de prenhez calculada pelo modelo e os fatores que pesaram no resultado, permitindo comparar acasalamentos antes de decidir em campo.

## 5. GeneMatch — sugestão de acasalamentos

Motor de ranqueamento genético que cruza todas as combinações viáveis de machos e fêmeas do rebanho e devolve as melhores.

- **Escolha do objetivo de produção**: corte, leite ou fertilidade. O peso de cada atributo muda conforme o objetivo.
- **Score de compatibilidade** por par, com **penalização por endogamia** quando macho e fêmea compartilham a mesma raça.
- **Justificativa textual** ("Por que este par?") e ganhos estimados para cada sugestão, em vez de um número isolado.
- **Opt-in por animal** — o campo `disponivel_match` controla se o animal entra no pool, permitindo compartilhamento de reprodutores entre produtores diferentes.

## 6. Calendário reprodutivo

- **Registro de eventos** por animal: cio, inseminação, diagnóstico de gestação, parto e desmame.
- **Dados por evento** — data, animal, reprodutor/sêmen utilizado, técnico responsável, confirmação de gestação, data prevista de parto e observações livres.
- **Próximos eventos** e **cio previsto**, com monitoramento dos ciclos.

## 7. Relatórios e indicadores

Painel com filtro por espécie, consolidando:

- animais totais, número de fêmeas, animais em gestação
- taxa de prenhez do rebanho
- peso médio e ECC médio das fêmeas
- média de partos
- produção de leite média
- qualidade seminal média
- animais disponíveis no GeneMatch
- classificação qualitativa dos indicadores (de "Excelente" a "Melhorar")

## 8. GENIA Copilot — assistente de IA

Chat em linguagem natural que responde **com os dados reais do rebanho do produtor**: antes de cada pergunta, o app monta um prompt de sistema com o resumo do rebanho (espécies, sexos, indicadores) e o envia junto.

- Perguntas sugeridas para começar ("Qual é a situação atual do meu rebanho?", "Como melhorar a taxa de prenhez?", "Dicas para manejo reprodutivo de bovinos").
- Modelo `claude-3-haiku-20240307`, limite de 1024 tokens por resposta.

## 9. NFC — identificação física do animal

Gravação de tags NFC (brincos eletrônicos) com um registro NDEF do tipo URI apontando para a ficha pública do animal: `https://genia-inseminacao.vercel.app/a/<id>`. Ao aproximar o celular da tag, qualquer pessoa abre a ficha do animal direto no navegador, sem precisar do app instalado. O app marca `nfc_ativo` e a data da gravação.

## 10. Funcionamento offline

Arquitetura *offline-first*, pensada para propriedades rurais sem cobertura:

- todo o rebanho fica replicado no Room local
- cadastros, edições e eventos funcionam sem rede
- a predição de prenhez é local e nunca depende de internet
- login offline pelo hash da senha
- sincronização com o Supabase quando a conexão volta

---

## Modelo de dados

### Nuvem — Supabase (PostgreSQL)

| Tabela | Conteúdo | Usada pelo app |
|---|---|---|
| `genia_produtor` | perfil do produtor, vinculado ao Supabase Auth | sim |
| `genia_animal` | rebanho com todos os atributos genéticos e produtivos | sim |
| `genia_evento_reprodutivo` | inseminações, partos, diagnósticos, cios, desmames | sim |
| `genia_ciclo_cio` | ciclos de cio detectados e previsão do próximo | estrutura criada |
| `genia_pedigree` | relações de parentesco pai/mãe por geração | estrutura criada |
| `genia_semen` | estoque de doses de sêmen por produtor | estrutura criada |
| `genia_gene_match` | histórico de matches genéticos | estrutura criada |
| `genia_genetico_alerta` | alertas de risco genético por consanguinidade | estrutura criada |

O app Android lê e grava hoje nas três primeiras. As outras cinco existem no schema para o restante da plataforma e para evolução do app.

**Segurança:** Row Level Security habilitado nas 8 tabelas, com políticas por `auth.uid()` — cada produtor só alcança os próprios registros. A exceção é intencional: animais marcados como `disponivel_match` são visíveis a outros produtores, o que viabiliza o GeneMatch entre fazendas. Privilégios de tabela concedidos apenas ao role `authenticated`.

### Local — Room / SQLite

Quatro tabelas: `produtores`, `animais`, `eventos_reprodutivos` e `ciclos_cio`. Schema na versão 6, com migrations incrementais.

---

## Observações técnicas

- **Credenciais** ficam no `local.properties`, fora do controle de versão, e entram no app como `BuildConfig` em tempo de compilação. O repositório traz um `local.properties.example` como referência. Keystores de assinatura também estão fora do versionamento.
- **Backup automático desativado** (`allowBackup="false"` e regras de extração explícitas). O Android Auto Backup restaurava o banco local e a sessão na reinstalação, o que devolvia dados órfãos de ambientes anteriores.
- **Chave da API Claude embarcada no APK.** É adequado para desenvolvimento e demonstração, mas extraível por descompilação. Para distribuição pública, o caminho é mover a chamada para uma Edge Function do Supabase atuando como proxy.
- **Restauração de sessão** depende apenas da persistência interna do SDK do Supabase — a função `restaurarSessao()` existe no `AuthRepository` mas não é chamada por ninguém. Se a sessão se perder, as consultas falham com erro de privilégio explícito, por decisão de projeto (o role `anon` não recebeu GRANT), em vez de retornar listas vazias em silêncio.
- **Setup do banco** concentrado em um único script idempotente, `supabase_setup.sql`: extensões, tipos, 8 tabelas, índices, RLS, políticas e privilégios.
