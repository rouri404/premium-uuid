---
layout: page
sidebar: false
title: PremiumUUID
titleTemplate: false
home:
  tagline: UUIDs reais da Mojang em servidores Paper offline. Jogadores premium mantêm inventário, estatísticas e permissões.
  actions:
    - text: Primeiros passos
      link: /pt/guide/getting-started
    - text: Baixar
      link: https://modrinth.com/plugin/premiumuuid
    - text: GitHub
      link: https://github.com/rouri404/premium-uuid
  compare:
    title: O que muda quando o Notch entra
    rows:
      - label: Sem o plugin
        uuid: b50ad385-829d-3141-a216-7e7d7539ba7f
        note: UUID offline
      - label: Com o PremiumUUID
        uuid: 069a79f4-44e9-4726-a5be-fca90e38aaf5
        note: o UUID real da Mojang
  notice:
    title: Ele não verifica a posse da conta
    text: Qualquer pessoa pode entrar com qualquer nick premium e receber os dados daquela conta. Use só em servidores privados, onde você confia em todos os jogadores.
    link: /pt/guide/getting-started#aviso-importante
    more: Leia o aviso
  topics:
    - title: Automático
      text: Nicks premium recebem o UUID real no login. Os demais continuam com o offline.
      link: /pt/guide/how-it-works
    - title: Nunca bloqueia um login
      text: Se a Mojang estiver lenta ou fora do ar, usa o cache ou o UUID offline.
      link: /pt/guide/how-it-works
    - title: Overrides
      text: Ligue ou desligue a checagem premium para um único nick.
      link: /pt/guide/overrides
    - title: O ban segue o jogador
      text: Um ban vale para o UUID offline e para o premium do mesmo nick.
      link: /pt/guide/bans-and-whitelist
    - title: Servidor já existente
      text: Leve inventários e estatísticas do UUID offline para o premium.
      link: /pt/guide/existing-server
    - title: Paper 1.21.1 – 26.4.1
      text: Testado de ponta a ponta em oito versões do Paper a cada commit.
      link: /pt/reference/compatibility
---

<Home />
