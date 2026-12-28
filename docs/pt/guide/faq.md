# Perguntas frequentes

## Ele substitui um plugin de login?

Não. O PremiumUUID não confere quem está entrando, só se o nick pertence a uma conta premium. [Leia o aviso](/pt/guide/getting-started#aviso-importante).

## Quem não tem Minecraft original ainda consegue entrar?

Sim. A pessoa continua com o UUID offline, como antes.

## Funciona com `online-mode=true`?

Não há motivo para usar nesse caso: a Mojang já fornece os UUIDs reais.

## E se a Mojang estiver fora do ar?

Os jogadores entram do mesmo jeito. O plugin usa a última resposta conhecida ou, se não houver, o UUID offline. [Veja como](/pt/guide/how-it-works#backoff-da-api-da-mojang).

## O que acontece se eu remover o plugin?

Os jogadores premium voltam ao UUID offline, e o servidor carrega os dados salvos com ele. Os dados premium continuam no disco.

## Funciona no Spigot ou no Folia?

Não, só no Paper e provavelmente nos forks dele. [Veja a compatibilidade](/pt/reference/compatibility).
