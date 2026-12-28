---
layout: page
sidebar: false
title: PremiumUUID
titleTemplate: false
home:
  tagline: Real Mojang UUIDs on offline-mode Paper servers. Premium players keep their inventories, stats and permissions.
  actions:
    - text: Get started
      link: /guide/getting-started
    - text: Download
      link: https://modrinth.com/plugin/premiumuuid
    - text: GitHub
      link: https://github.com/rouri404/premium-uuid
  compare:
    title: What changes when Notch joins
    rows:
      - label: Without the plugin
        uuid: b50ad385-829d-3141-a216-7e7d7539ba7f
        note: offline UUID
      - label: With PremiumUUID
        uuid: 069a79f4-44e9-4726-a5be-fca90e38aaf5
        note: the real Mojang UUID
  notice:
    title: It does not verify account ownership
    text: Anyone can join with any premium nickname and get that account's data. Use it only on private servers where you trust every player.
    link: /guide/getting-started#important-notice
    more: Read the notice
  topics:
    - title: Automatic
      text: Premium nicknames get their real UUID at login. Everyone else keeps the offline one.
      link: /guide/how-it-works
    - title: Never blocks a login
      text: If Mojang is slow or down, the cache or the offline UUID is used.
      link: /guide/how-it-works#backing-off-from-mojang
    - title: Overrides
      text: Turn the premium check on or off for a single nickname.
      link: /guide/overrides
    - title: Bans follow the player
      text: A ban counts for both the offline and the premium UUID of a nickname.
      link: /guide/bans-and-whitelist
    - title: Existing servers
      text: Move inventories and stats from offline to premium UUIDs.
      link: /guide/existing-server
    - title: Paper 1.21.1 – 26.4.1
      text: Tested end to end on eight Paper versions on every commit.
      link: /reference/compatibility
---

<Home />
