# Como funciona

O PremiumUUID escolhe o UUID enquanto o jogador se conecta, antes de ele entrar no mundo. Ele segue estas etapas em ordem e para assim que uma delas dá uma resposta:

| Etapa | Resposta |
|-------|----------|
| **1. Existe um override?** | `disable` → UUID offline<br>`enable` → vai para a etapa 3 |
| **2. O `premium-uuid-enabled` está ligado?** | Não → UUID offline |
| **3. O nick está no cache?** | Sim → a resposta salva, premium ou offline |
| **4. A Mojang conhece o nick?** | Sim → UUID premium<br>Não → UUID offline |
| **5. A Mojang não respondeu?** | Cache expirado ou, se não houver, o UUID offline |

As respostas da etapa 4 ficam no cache por `cache.ttl-minutes`. Nicks que a Mojang não aceitaria (qualquer coisa além de 1 a 16 letras, números ou `_`) pulam a consulta e recebem o UUID offline.

::: details Detalhes técnicos
A decisão acontece no `AsyncPlayerPreLoginEvent`, na prioridade mais baixa. A consulta é `GET https://api.mojang.com/users/profiles/minecraft/<nick>`: HTTP 200 significa premium, e 204 ou 404 significam não premium. Timeout, erro de rede, HTTP 429 ou resposta malformada contam como falha.
:::

::: tip O login sempre acontece
Nenhuma falha da API bloqueia o login nem o atrasa além de `mojang-api.timeout-ms`.
:::

## Backoff da API da Mojang

Para não sobrecarregar a API quando ela está com problemas:

| Situação | Comportamento |
|----------|---------------|
| Toda consulta | Limitada por `mojang-api.timeout-ms` do início ao fim, incluindo a leitura da resposta. |
| HTTP 429 (rate limit) | Nenhum nick é consultado por 60 segundos, ou pelo tempo do cabeçalho `Retry-After`. |
| Qualquer outra falha | O mesmo nick só é consultado de novo após 30 segundos, para que reconexões em sequência não batam na API. |

Durante o backoff, os logins usam o cache ou o UUID offline, exatamente como no passo 5.

## Se o jogador já estiver online

O UUID de um nick pode mudar com o jogador online: você define um override, muda o `premium-uuid-enabled` ou limpa o cache e a Mojang não responde. O jogador mantém o UUID atual até o próximo login.

Esse login encerra a sessão antiga, com a mensagem do vanilla de quem conectou de outro lugar, para que o nick não fique online duas vezes com UUIDs diferentes. Como no vanilla, `Alex` e `alex` com UUID offline continuam sendo dois jogadores.

## Onde os dados ficam

| Arquivo | Conteúdo |
|---------|----------|
| `plugins/PremiumUUID/config.yml` | Configurações do plugin. Veja [Configuração](/pt/reference/configuration). |
| `plugins/PremiumUUID/uuid-cache.yml` | Resultado das consultas por nick: UUID, se é premium e quando foi consultado. Salvo a cada 5 minutos (só quando mudou) e ao desligar o servidor. |
| `plugins/PremiumUUID/overrides.yml` | Overrides por nick. Veja [Overrides](/pt/guide/overrides). |

Se um desses arquivos tiver um erro de sintaxe, o console mostra a linha e o arquivo fica como está. Veja [Solução de problemas](/pt/guide/troubleshooting#o-console-diz-que-um-arquivo-nao-e-valido).
