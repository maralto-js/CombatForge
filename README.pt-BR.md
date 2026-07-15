# CombatForge

<div align="center">

[![English](https://img.shields.io/badge/lang-English-6e7681?style=for-the-badge)](README.md)
[![Português](https://img.shields.io/badge/lang-Portugu%C3%AAs-2ea44f?style=for-the-badge)](README.pt-BR.md)

**Engine de combate e XP baseada em nível para servidores RPG de Minecraft**

![Java](https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Minecraft](https://img.shields.io/badge/Minecraft-1.21-62B47A?style=for-the-badge&logo=minecraft&logoColor=white)
![Paper](https://img.shields.io/badge/Paper-API-blue?style=for-the-badge)
![License](https://img.shields.io/badge/License-MIT-green?style=for-the-badge)

</div>

---

## O que é?

O CombatForge escala **dano e XP por nível**. Um mob de nível 50 bate mais forte num jogador de
nível 30 do que num de nível 60, e o XP que ele dá segue a mesma lógica. Funciona com **qualquer**
plugin de RPG — ou com nenhum.

Grátis e open source (MIT). Sem paywall, sem phone-home, sem telemetria saindo do seu servidor.

---

## Funcionalidades

- **Dano escalado por nível** — mob→player e player→mob, com clamps configuráveis.
- **XP por nível** — `base × clamp(ratio) × elite × fração-de-dano`, configurável por mob.
- **Entrega de XP universal** — API do MMOCore, qualquer comando de console, XP vanilla, ou nada.
- **Fonte de nível universal** — qualquer placeholder do PlaceholderAPI para jogadores; MythicMobs,
  PDC (LevelledMobs), nametags, ou uma tabela vanilla para mobs.
- **Anti-farm** — retornos decrescentes em janela deslizante, por tipo de mob.
- **Penalidade de overlevel** — impede que jogadores de nível alto farmem zonas iniciais.
- **Ranking de jogadores** — placar all-time de kills e XP, com placeholders do PlaceholderAPI.
- **Telemetria diária** — `/combatforge top` e snapshot em CSV; avisa quando um mob domina o XP.
- **API para devs** — evento `CombatXpGainEvent` cancelável para outros plugins.
- **Controle por mundo** — desliga tudo em lobbies e hubs.
- **Idiomas** — inglês, português e espanhol já inclusos.

---

## Novidades da 2.0.0

**O CombatForge se chamava NemonicCombat.** Esta versão renomeia o projeto e o abre — agora é
grátis, licenciado sob MIT, sem verificação de licença e sem nenhum dado saindo do seu servidor.

Destaques:

- **Grátis e open source** — o licenciamento por servidor acabou de vez.
- **Funciona com qualquer plugin de RPG** — a entrega de XP e a leitura de nível são totalmente
  configuráveis, então o MMOCore não é mais obrigatório. Servidores vanilla também funcionam.
- **Ranking de jogadores** — placar all-time de kills/XP, `/combatforge ranking` e placeholders.
- **Suporte a LevelledMobs** — nível de mob lido do PersistentDataContainer.
- **Multi-idioma** — inglês, português e espanhol.
- **API para devs** — evento `CombatXpGainEvent` cancelável.
- **Controle por mundo** e **penalidade de overlevel** para zonas iniciais.
- **Fix de Slime/Magma Cube** — enxames pós-split não batem mais igual ao mob original.

### Migrando do NemonicCombat

1. Remova o `NemonicCombat.jar` antigo e coloque o `CombatForge.jar`.
2. No primeiro start, o `config.yml` e o `mobs.yml` são **copiados automaticamente** de
   `plugins/NemonicCombat/` para `plugins/CombatForge/`. A pasta antiga fica intacta como backup.
3. Chaves novas de config caem em defaults seguros — revise com `/combatforge status`.
4. O comando agora é `/combatforge` (alias `/cforge`). A permissão antiga `nemoniccombat.admin`
   ainda é aceita, mas migre seus grupos para `combatforge.admin`.

---

## Requisitos

| Dependência | Obrigatório | Uso |
|---|---|---|
| Paper 1.21+ | **Sim** | API base |
| Java 21 | **Sim** | Compilação e runtime |
| PlaceholderAPI | Não | Lê o nível do jogador; expõe os placeholders do CombatForge |
| MMOCore | Não | Níveis de jogador e entrega de XP via API |
| MythicMobs | Não | Níveis de mobs customizados e XP por mob |
| LevelledMobs | Não | Níveis de mob via PersistentDataContainer |

**Nada além de Paper e Java é obrigatório.** Sem um plugin de RPG, todo jogador é tratado como
`level.player-default` e você ainda pode usar o XP vanilla.

---

## Download

Baixe o jar mais recente em [**Releases**](../../releases), ou direto da pasta
[`dist/`](dist) deste repositório.

## Instalação

1. Coloque o `.jar` em `plugins/`
2. Inicie o servidor
3. Edite `plugins/CombatForge/config.yml` e `plugins/CombatForge/mobs.yml`
4. Rode `/combatforge reload`

---

## Configuração

### Fonte de nível

O CombatForge nunca inventa níveis — ele lê de onde você escolher.

```yaml
level:
  player-placeholder: "%mmocore_level%"   # qualquer placeholder do PAPI; "" desativa
  player-default: 1                        # fallback quando o placeholder falha
  mob-nametag-pattern: "(?i)(?:lvl?|level)\\.?\\s*(\\d+)"
  read-mob-pdc: true                       # LevelledMobs e similares
```

Ordem de detecção do nível de mob: **MythicMobs → chave `level` no PDC → nametag → tabela vanilla**.

### Entrega de XP

```yaml
xp-delivery:
  mode: mmocore        # mmocore | command | vanilla | none
  give-command: "mmocore admin exp give {player} main {xp}"
```

| Modo | Comportamento |
|---|---|
| `mmocore` | API do MMOCore (mais rápido), com fallback para o `give-command` |
| `command` | Roda o `give-command` no console — funciona com **qualquer** plugin |
| `vanilla` | XP vanilla do Minecraft |
| `none` | Não entrega (apenas telemetria e floating text) |

Exemplo para o AureliumSkills:

```yaml
xp-delivery:
  mode: command
  give-command: "aureliumskills addxp {player} fighting {xp}"
```

### Outros blocos

```yaml
language: en           # en | pt | es
worlds:
  disabled: [lobby]    # o CombatForge não atua nesses mundos
anti-farm:
  enabled: true
  window-seconds: 600
  dr-decrement: 0.05   # -5% de XP por kill repetido do mesmo tipo de mob
  dr-floor: 0.20       # nunca abaixo de 20%
```

XP base por mob, multiplicadores de elite e caps ficam no `mobs.yml`.

---

## Comandos

Todos os comandos exigem `combatforge.admin` (padrão: OP).

| Comando | Descrição |
|---|---|
| `/combatforge reload` | Recarrega `config.yml` e `mobs.yml` |
| `/combatforge status [reset]` | Métricas: uptime, hits, XP, caches |
| `/combatforge debug <on\|off>` | Liga/desliga os logs de debug de combate |
| `/combatforge top [xp\|kills]` | Mobs que mais deram XP ou kills hoje |
| `/combatforge ranking [xp\|kills]` | Ranking all-time de jogadores |
| `/combatforge simulate <nívelMob> <nívelPlayer>` | Simula dano e XP para dois níveis |

Alias: `/cforge`

---

## PlaceholderAPI

| Placeholder | Retorna |
|---|---|
| `%combatforge_kills_today%` / `%combatforge_xp_today%` | Totais do servidor hoje |
| `%combatforge_top_mob%` / `%combatforge_top_mob_xp%` | Mob que mais deu XP hoje |
| `%combatforge_total_kills%` / `%combatforge_total_xp%` | Totais desde o start |
| `%combatforge_player_kills%` / `%combatforge_player_xp%` | Jogador atual, all-time |
| `%combatforge_rank_kills%` / `%combatforge_rank_xp%` | Posição do jogador atual |
| `%combatforge_top_kills_name_N%` / `%combatforge_top_kills_value_N%` | N-ésimo jogador por kills |
| `%combatforge_top_xp_name_N%` / `%combatforge_top_xp_value_N%` | N-ésimo jogador por XP |

`N` vai de 1 a 10. O kill é creditado a quem deu mais dano no mob; o XP é dividido pela fração
de dano de cada um.

---

## API para desenvolvedores

O `CombatXpGainEvent` dispara antes do XP ser entregue. Ele é cancelável e o valor é alterável —
use para boosts de fim de semana, vetar XP em arenas, ou multiplicadores customizados.

```java
@EventHandler
public void onCombatXp(CombatXpGainEvent event) {
    if (isWeekend()) {
        event.setXp(event.getXp() * 2);
    }
    if (isInArena(event.getPlayer())) {
        event.setCancelled(true);
    }
}
```

Getters disponíveis: `getPlayer()`, `getMobId()`, `getMobLevel()`, `getPlayerLevel()`, `getXp()`.

---

## Compilando

Requer JDK 21 e Maven:

```bash
mvn clean package
```

O jar é gerado em `target/CombatForge-<versão>.jar`. Rode os testes com `mvn test`.

---

## Divulgue

O CombatForge é grátis para todos — sem paywall, sem license key, sem pegadinha.

Se ele ajudar o seu servidor, a única coisa que peço em troca é que você **divulgue**: dê uma star
no repo, comente com outros donos de servidor, ou deixe um crédito na sua lista de `/plugins` ou no
Discord. É isso que mantém um projeto grátis vivo e faz mais gente encontrá-lo.

Achou um bug ou tem uma ideia? Abra uma [issue](../../issues) — feedback também conta como divulgação.

## Licença

[MIT](LICENSE) — livre para usar, modificar e redistribuir, inclusive em servidores comerciais.
Crédito é apreciado, mas não obrigatório.
