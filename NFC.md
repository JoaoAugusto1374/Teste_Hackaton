# NFC — como funciona e o que falta no site

Este documento é o contrato entre o app Android (este repositório) e o site
`genia_site` (outro repositório). O lado do app está **pronto**. O que falta
está isolado na seção [Pendências no site](#pendências-no-site).

---

## O desenho

A tag NFC do brinco grava uma única coisa: uma URL.

```
https://genia-inseminacao.vercel.app/a/<slug_publico>
```

A partir dela, dois caminhos acontecem sozinhos — é o comportamento padrão de
App Links do Android, não precisa de escolha do usuário:

| Quem encosta o celular | O que acontece |
|---|---|
| Produtor com o app instalado | O **app** abre a ficha completa, direto do banco local — **funciona sem internet** |
| Qualquer pessoa sem o app | O **navegador** abre a ficha pública do site |
| Pessoa com o app, animal de outro produtor | O app abre a **ficha pública** (só identificação e pedigree) |

### Por que `slug_publico` e não o id do animal

A tag é física: qualquer um que encoste o celular lê a URL. Se ela carregasse o
UUID do Supabase, bastaria ler uma tag para deduzir o padrão e varrer as fichas
do rebanho inteiro. O `slug_publico` é um token aleatório por animal, sem
relação com nenhum outro dado, e a consulta exige o slug exato.

---

## O que já está pronto no app

### Identidade gerada no aparelho

O `supabaseId` e o `slugPublico` nascem no app, no momento de salvar o animal —
não no `INSERT` do Postgres. Essa foi a mudança que destravou o uso offline:
antes, um animal cadastrado no campo não tinha id até sincronizar, e o botão de
NFC respondia *"animal não sincronizado"*. Agora a URL existe desde o primeiro
instante, e o servidor recebe esse mesmo id quando a sincronização acontecer.

Animais cadastrados antes desta versão ganham identidade sozinhos ao abrir a
ficha (`AnimalRepository.garantirIdentidade`).

### Estado da gravação persistido

`nfcAtivo` e `nfcGravadaEm` agora existem no Room (migration 6→7), no domínio e
no `AnimalDto`. Antes as colunas existiam só no Postgres: o app gravava a tag e
esquecia que havia gravado.

### Leitura da tag pelo app

`AndroidManifest.xml` declara dois `intent-filter` na `MainActivity`:

- **App Link** (`VIEW` + `autoVerify`) para `https://<host>/a/`
- **`NDEF_DISCOVERED`** para o mesmo host e caminho

`MainActivity` trata o intent na abertura fria e, graças a `launchMode="singleTask"`,
também com o app já aberto (`onNewIntent`). O slug é resolvido **primeiro no banco
local** — caso do próprio rebanho, que funciona sem rede — e só recorre à ficha
pública online quando o animal não é do produtor.

### Domínio configurável

O host **não está chumbado no código**. Vem de `SITE_HOST` no `local.properties`
e alimenta ao mesmo tempo a URL gravada na tag (`BuildConfig.SITE_HOST`) e o
`intent-filter` do manifest (via `manifestPlaceholders`). Trocar o domínio é uma
linha:

```properties
SITE_HOST=fichas.genia.com.br
```

> **Atenção:** a URL gravada na tag é permanente. Tags gravadas com o domínio
> antigo deixam de abrir se o domínio mudar. Antes de trocar, garanta que o
> endereço novo é definitivo — ou mantenha o antigo redirecionando.

---

## Pendências no site

### 1. Rodar o SQL da ficha pública

Está em `supabase_setup.sql`, seção 14. Cria `rpc_genia_ficha_publica(p_slug)`.
O script é idempotente — pode rodar de novo no banco atual.

Ele também preenche `slug_publico` dos animais que ainda estiverem sem.

**Por que uma função e não um `GRANT` na tabela:** o role `anon` continua sem
permissão nenhuma em `genia_animal`. Ele só pode chamar essa função, que exige o
slug exato, devolve uma linha e expõe apenas os campos da ficha.

**Campos que a função devolve:**

```
slug_publico, nome, especie, raca, linhagem, sexo,
data_nascimento, foto_url, nome_pai, raca_pai, nome_mae, raca_mae
```

**LGPD — ficam de fora, deliberadamente:** produtor e seus dados, município,
RFID, peso, escore corporal, produção de leite, histórico reprodutivo, chance de
prenhez e disponibilidade no GeneMatch.

### 2. Criar a rota `/a/[slug]`

Hoje `https://genia-inseminacao.vercel.app/a/<qualquer-coisa>` devolve HTTP 200 com o
shell genérico do Next.js — a rota dedicada ainda não existe.

A página deve chamar a função via PostgREST, usando **a anon key** (a função já
está liberada para `anon`; não use a service role no cliente):

```js
const { data, error } = await supabase
  .rpc('rpc_genia_ficha_publica', { p_slug: slug })

// data é um array; a ficha é data[0]. Vazio = slug inexistente -> 404.
```

Ou por HTTP direto:

```
POST https://<projeto>.supabase.co/rest/v1/rpc/rpc_genia_ficha_publica
apikey: <anon key>
Content-Type: application/json

{ "p_slug": "<slug>" }
```

Renderize no servidor quando puder: a tag costuma ser lida com sinal ruim, e
HTML pronto abre muito mais rápido que um bundle que ainda precisa buscar dados.

### 3. Publicar o `assetlinks.json`

Sem ele o App Link **não é verificado**: o Android passa a perguntar ao usuário
se quer abrir no app ou no navegador, em vez de abrir o app direto. Tudo continua
funcionando — só deixa de ser automático.

Publique em `https://genia-inseminacao.vercel.app/.well-known/assetlinks.json`, servido
como `application/json`, sem redirecionamento:

```json
[{
  "relation": ["delegate_permission/common.handle_all_urls"],
  "target": {
    "namespace": "android_app",
    "package_name": "com.genoboi",
    "sha256_cert_fingerprints": [
      "2F:6D:46:54:8D:6D:F0:94:94:45:7E:38:3A:27:E2:C9:C7:0F:87:D7:8B:67:97:A2:56:AC:B2:8D:7B:02:43:5A"
    ]
  }
}]
```

> O fingerprint acima é o do **keystore de debug** desta máquina — serve para
> testar agora. O APK de release é assinado com `app/genia.keystore`, que **não
> está neste repositório**. Antes de publicar o app, acrescente também o
> fingerprint de release ao array (os dois podem conviver):
>
> ```
> keytool -list -v -keystore app/genia.keystore -alias genia | grep SHA256
> ```

### 4. CORS

Se a página buscar os dados no navegador (client-side), libere o domínio do site
no Supabase. Com renderização no servidor, não é necessário.

---

## Como testar

**Sem tag NFC**, simulando o link pelo adb:

```
adb shell am start -a android.intent.action.VIEW \
  -d "https://genia-inseminacao.vercel.app/a/<slug>"
```

Pegue um slug real com:

```sql
SELECT nome, slug_publico FROM public.genia_animal LIMIT 5;
```

**Com tag:** abra a ficha de um animal → *Cadastrar Tag NFC* → encoste a tag.
Depois bloqueie a tela, encoste de novo e confirme que o app abre na ficha certa.
Para validar o offline, ligue o modo avião antes de encostar: a ficha do seu
próprio rebanho deve abrir normalmente.

**Verificar o App Link** depois de publicar o assetlinks:

```
adb shell pm verify-app-links --re-verify com.genoboi
adb shell pm get-app-links com.genoboi
```
