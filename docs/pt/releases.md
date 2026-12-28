# Releases

Para atualizar, troque o jar em `plugins/` e reinicie o servidor. Todas as versões também estão no [Modrinth](https://modrinth.com/plugin/premiumuuid).

## v1.3.2 <Badge type="tip" text="Atual" /> {#v1-3-2}

27 de dezembro de 2026 · [Baixar](https://github.com/rouri404/premium-uuid/releases/download/v1.3.2/PremiumUUID-1.3.2.jar) · [Notas completas (em inglês)](https://github.com/rouri404/premium-uuid/releases/tag/v1.3.2)

Versão de segurança. **Recomendamos atualizar em todos os servidores.**

**Corrigido**

- Entrar com um nick como `.Notch` podia fazer o `Notch` real perder o UUID premium, e com ele o inventário, após um reinício. Os overrides tinham o mesmo problema.
- Quem estava na whitelist com outra identidade podia entrar mesmo com ban de IP ou servidor cheio.
- Era possível burlar um ban trocando maiúsculas e minúsculas do nick.
- O `/pardon` por RCON ou `/execute` não perdoava todas as identidades.
- O mesmo nick podia ficar online duas vezes depois que o UUID mudava. Agora o novo login encerra a sessão antiga.
- Arquivos com erro de sintaxe não são mais apagados nem trocados pelos padrões.
- Valores inválidos no `config.yml` não quebram mais as consultas nem sobrescrevem outros arquivos.

**Melhorado**

- Testado no Paper 26.4.1, que ainda está em beta.
- O `/premiumuuid reload` mostra o que está errado no `config.yml`.
- O `/premiumuuid status` mostra o override de um jogador que não está no cache.

**Antes de atualizar**

- Um ban em `Carlos` agora também barra `CARLOS`.
- O `cache.file` precisa ficar dentro da pasta do plugin. Se não ficar, é usado o `uuid-cache.yml`.
- Para voltar à v1.3.1, apague antes o `uuid-cache.yml`.

## v1.3.1 {#v1-3-1}

19 de outubro de 2026 · [Baixar](https://github.com/rouri404/premium-uuid/releases/download/v1.3.1/PremiumUUID-1.3.1.jar) · [Notas completas (em inglês)](https://github.com/rouri404/premium-uuid/releases/tag/v1.3.1)

Versão de segurança. **Recomendamos atualizar em todos os servidores.**

**Corrigido**

- Qualquer jogador podia digitar `/pardon` e retirar os bans de todas as identidades de um nick. Agora é preciso ter permissão para perdoar.
- Bans de IP e de outros plugins não são mais retirados.
- Ops fora do `whitelist.json` não são mais expulsos.
- A mensagem original de expulsão é mantida, por exemplo quando o servidor está cheio.
- Nicks incomuns ou uma resposta malformada da Mojang não causam mais erros no login.

**Melhorado**

- O `timeout-ms` agora limita a consulta inteira, e o plugin espera antes de consultar a Mojang de novo após uma falha.
- O `/premiumuuid reload` avisa que `cache.file` exige reiniciar.
- Menos gravações em disco, todas fora da thread principal.

## v1.3.0 {#v1-3-0}

1 de outubro de 2026 · [Baixar](https://github.com/rouri404/premium-uuid/releases/download/v1.3.0/PremiumUUID-1.3.0.jar) · [Notas completas (em inglês)](https://github.com/rouri404/premium-uuid/releases/tag/v1.3.0)

**Adicionado**

- `/premiumuuid reset <nick>` remove um override.

**Melhorado**

- O `/premiumuuid status` mostra `unset` quando não há override.

## v1.2.0 {#v1-2-0}

12 de setembro de 2026 · [Baixar](https://github.com/rouri404/premium-uuid/releases/download/v1.2.0/PremiumUUID-1.2.0.jar) · [Notas completas (em inglês)](https://github.com/rouri404/premium-uuid/releases/tag/v1.2.0)

**Corrigido**

- Era possível burlar um ban alternando entre o UUID offline e o premium.
- Um jogador perdoado pode voltar na hora, sem esperar o cache expirar.

**Melhorado**

- Quem não tem permissão não vê mais os comandos no autocompletar.

## v1.1.1 {#v1-1-1}

5 de setembro de 2026 · [Baixar](https://github.com/rouri404/premium-uuid/releases/download/v1.1.1/PremiumUUID-1.1.1.jar) · [Notas completas (em inglês)](https://github.com/rouri404/premium-uuid/releases/tag/v1.1.1)

**Alterado**

- `lookup` virou `status`, `active` virou `enable` e `inactive` virou `disable`.

**Corrigido**

- Jogadores na whitelist eram expulsos depois que um override mudava o UUID deles.

## v1.1.0 {#v1-1-0}

4 de setembro de 2026 · [Baixar](https://github.com/rouri404/premium-uuid/releases/download/v1.1.0/PremiumUUID-1.1.0.jar) · [Notas completas (em inglês)](https://github.com/rouri404/premium-uuid/releases/tag/v1.1.0)

**Adicionado**

- Overrides por nick, salvos em `overrides.yml`.

## v1.0.0 {#v1-0-0}

3 de setembro de 2026 · [Baixar](https://github.com/rouri404/premium-uuid/releases/download/v1.0.0/PremiumUUID-1.0.0.jar) · [Notas completas (em inglês)](https://github.com/rouri404/premium-uuid/releases/tag/v1.0.0)

Primeira versão estável: resolução de UUID no login, cache em disco, fallback offline e comandos administrativos.
