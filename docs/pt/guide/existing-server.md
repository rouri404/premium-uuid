# Servidor já existente

Ao instalar o PremiumUUID em um servidor que já tem jogadores, cada jogador premium troca o UUID offline pelo UUID da Mojang. O inventário não é apagado: ele continua salvo com o UUID antigo.

Há duas opções para cada jogador.

## Manter o UUID antigo

É a opção mais simples. O jogador continua com o UUID offline e nada muda de lugar:

```text
/premiumuuid disable <nick>
```

## Levar os dados para o UUID premium

::: warning Faça um backup antes
Pare o servidor e copie a pasta inteira do mundo antes de renomear qualquer arquivo.
:::

1. Com o servidor ligado, peça para o jogador entrar uma vez. Depois rode `/premiumuuid status <nick>` e copie o UUID, que é o **novo**.
2. Descubra aqui o UUID **antigo**. Maiúsculas e minúsculas fazem diferença:

   <OfflineUuid label="Nick" copy="Copiar" copied="Copiado" invalid="Use de 1 a 16 letras, números ou _" />

3. Pare o servidor.
4. Em cada pasta abaixo, apague ou mova o arquivo com o nome do UUID novo e renomeie o arquivo antigo para o UUID novo.
5. Ligue o servidor e peça para o jogador entrar.

| Dados | Paper 1.21.x | Paper 26.x |
|-------|--------------|------------|
| Inventário e posição (`.dat`) | `world/playerdata/` | `world/players/data/` |
| Estatísticas (`.json`) | `world/stats/` | `world/players/stats/` |
| Conquistas (`.json`) | `world/advancements/` | `world/players/advancements/` |

Se a pasta do seu mundo tiver outro nome, procure dentro dela.

## O que não é levado

- **Outros plugins.** Casas, saldos, terrenos e permissões podem estar salvos por UUID. Veja a documentação de cada plugin.
- **Animais domesticados.** Eles guardam o UUID antigo do dono.

Bans do vanilla e a whitelist não precisam de ajuste: o PremiumUUID [verifica os dois UUIDs](/pt/guide/bans-and-whitelist).
