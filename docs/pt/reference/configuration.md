# Configuração

Arquivo: `plugins/PremiumUUID/config.yml`. Ele é criado com estes valores padrão na primeira inicialização:

```yaml
premium-uuid-enabled: true

mojang-api:
  timeout-ms: 3000

cache:
  file: "uuid-cache.yml"
  ttl-minutes: 1440       # 24 horas

fallback:
  log-warning: true

logging:
  level: "INFO"           # INFO | DEBUG
```

| Chave | Descrição | Padrão |
|-------|-----------|--------|
| `premium-uuid-enabled` | Toggle principal da resolução de UUID premium. O [tratamento de ban e whitelist](/pt/guide/bans-and-whitelist) continua ativo. | `true` |
| `mojang-api.timeout-ms` | Tempo máximo de uma consulta completa à Mojang, em milissegundos. Deve ser maior que 0 e bem menor que `30000`, porque o servidor derruba logins que levam 30 segundos. | `3000` |
| `cache.file` | Arquivo de cache dentro da pasta do plugin. Não pode ser `config.yml` nem `overrides.yml`. Exige reinício. | `uuid-cache.yml` |
| `cache.ttl-minutes` | Tempo até uma entrada do cache ser consultada de novo. `0` ou menos significa que nunca expira. | `1440` |
| `fallback.log-warning` | Registra um aviso no log ao cair no UUID offline. | `true` |
| `logging.level` | `INFO` só para decisões, `DEBUG` para detalhes das chamadas à API. | `INFO` |

## Recarregando

O `/premiumuuid reload` aplica todas as configurações na hora, menos o `cache.file`, que só é lido na inicialização. O comando avisa quando o `cache.file` mudou.

## Configurações inválidas

Um valor que não pode ser usado, como `timeout-ms: 0` ou um `cache.file` fora da pasta do plugin, é trocado pelo padrão, com um aviso no console ou na resposta do `/premiumuuid reload`.

O `premium-uuid-enabled` é a exceção, para que um erro de digitação nunca ligue os UUIDs premium: qualquer valor que não seja `true` ou `false` conta como desligado na inicialização e mantém o estado atual no reload.

Se o arquivo inteiro tiver um erro de sintaxe, como aspas não fechadas:

- **No reload**, nada muda e o comando mostra a linha com o erro.
- **Na inicialização**, valem os padrões, menos no `premium-uuid-enabled`: ele fica como está escrito no arquivo, ou desligado se não der para ler.
