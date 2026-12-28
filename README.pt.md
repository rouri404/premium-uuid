<div align="center">

<img src=".github/assets/logo/banner.png" alt="PremiumUUID" width="720">

**UUIDs reais da Mojang em servidores Paper offline-mode.**<br>
Jogadores premium mantêm inventário, estatísticas e permissões.

[![Release](https://img.shields.io/github/v/release/rouri404/premium-uuid?style=plastic&label=release&color=00aa2c)](https://github.com/rouri404/premium-uuid/releases)
[![Modrinth](https://img.shields.io/modrinth/dt/premiumuuid?style=plastic&logo=modrinth&label=downloads&color=00aa2c)](https://modrinth.com/plugin/premiumuuid)
[![Paper](https://img.shields.io/badge/Paper-1.21.1%20%E2%80%93%2026.4.1-00aa2c?style=plastic)](https://premiumuuid.cotoo.dev/pt/reference/compatibility)
[![License](https://img.shields.io/github/license/rouri404/premium-uuid?style=plastic&color=00aa2c)](LICENSE)

<a href="https://modrinth.com/plugin/premiumuuid"><img src=".github/assets/modrinth.png" alt="Baixar no Modrinth" width="200"></a>

[Documentação](https://premiumuuid.cotoo.dev/pt/) · [Releases](https://github.com/rouri404/premium-uuid/releases) · [English](README.md)

</div>

Com `online-mode=false`, todo jogador recebe um UUID offline, mesmo quem tem Minecraft original. O PremiumUUID consulta cada nick na API da Mojang durante o login e, se existir uma conta premium, dá ao jogador o UUID real dela.

| `Notch` entra | UUID |
|---------------|------|
| Sem o plugin | `b50ad385-829d-3141-a216-7e7d7539ba7f` (offline) |
| Com o PremiumUUID | `069a79f4-44e9-4726-a5be-fca90e38aaf5` (Mojang) |

> [!CAUTION]
> **O PremiumUUID não verifica a posse da conta.** Ele só confere se o nick existe como conta premium. Qualquer pessoa pode entrar com qualquer nick premium e receber o UUID daquela conta, com acesso total ao inventário, às estatísticas e às permissões dela. **Use apenas em servidores privados, onde você confia em todos os jogadores.**

## Instalação

Requer Paper 1.21.1 ou mais recente e Java 21 ou mais recente.

1. Baixe o jar no [Modrinth](https://modrinth.com/plugin/premiumuuid) ou no [GitHub Releases](https://github.com/rouri404/premium-uuid/releases/latest).
2. Coloque-o na pasta `plugins/` do servidor.
3. Reinicie o servidor.

Funciona sem configurar nada. Vai instalar em um servidor que já tem jogadores? Leia antes a [página sobre servidores existentes](https://premiumuuid.cotoo.dev/pt/guide/existing-server): os jogadores premium passarão a usar um novo UUID.

## Funcionalidades

- **Nunca bloqueia um login.** Se a Mojang estiver lenta, fora do ar ou limitando consultas, é usado o cache expirado ou o UUID offline.
- **Cache persistente.** Os resultados ficam em disco com validade configurável, então a Mojang não é consultada a cada entrada.
- **Overrides por nick.** Force a checagem premium ligada ou desligada para um único jogador.
- **Bans e whitelist por identidade.** Os UUIDs offline e premium de um nick são tratados como o mesmo jogador, e o ban não diferencia maiúsculas.

## Comandos

Todos exigem a permissão `premiumuuid.admin` (padrão: op). `/puuid` é um atalho.

| Comando | O que faz |
|---------|-----------|
| `/premiumuuid status <nick>` | Mostra o resultado em cache e o override de um jogador |
| `/premiumuuid enable <nick>` | Sempre roda a checagem premium para esse nick |
| `/premiumuuid disable <nick>` | Nunca roda; o jogador fica com o UUID offline |
| `/premiumuuid reset <nick>` | Remove o override |
| `/premiumuuid clearcache [nick]` | Limpa uma entrada do cache, ou todas |
| `/premiumuuid reload` | Recarrega o `config.yml` |

## Configuração

`plugins/PremiumUUID/config.yml`, com os valores padrão:

```yaml
premium-uuid-enabled: true   # ban e whitelist continuam ativos quando false

mojang-api:
  timeout-ms: 3000           # limite de uma consulta completa

cache:
  file: "uuid-cache.yml"     # mudar exige reiniciar o servidor
  ttl-minutes: 1440          # 24 horas

fallback:
  log-warning: true

logging:
  level: "INFO"              # INFO | DEBUG
```

Todas as opções estão explicadas na [referência de configuração](https://premiumuuid.cotoo.dev/pt/reference/configuration).

## Como funciona

```mermaid
flowchart LR
    A["Jogador entra"] --> B{"Checagem premium ligada?"}
    B -- "não" --> O["UUID offline"]
    B -- "sim" --> C{"Está no cache?"}
    C -- "sim" --> R{"É premium?"}
    C -- "não" --> API["Consulta a Mojang"]
    API --> R
    R -- "sim" --> P["UUID da Mojang"]
    R -- "não" --> O

    style P fill:#00aa2c,stroke:#007b18,color:#fff
    style O fill:#6e7681,stroke:#57606a,color:#fff
```

O override decide a primeira etapa; sem ele, vale o `premium-uuid-enabled`. O [fluxo completo](https://premiumuuid.cotoo.dev/pt/guide/how-it-works) também cobre falhas e limites de consulta.

## Compilando

```bash
./gradlew jar   # Java 21+, saída em build/libs/
```

Contribuições são bem-vindas: veja o [CONTRIBUTING.md](CONTRIBUTING.md) (em inglês).

## Parceiro

Precisa de um servidor? A [RealisticNode](https://realisticnode.com/clients/aff.php?aff=177) oferece hospedagem de Minecraft.

*Link de afiliado: o projeto pode receber uma comissão se você comprar por ele.*

## Licença

[GNU GPL v3](LICENSE) ou posterior. Copyright (C) 2026 Gabriel Couto.

<sub>Não é um produto oficial do Minecraft. Não é aprovado pela Mojang ou pela Microsoft, nem associado a elas.</sub>
