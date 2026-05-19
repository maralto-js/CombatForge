# NemonicCombat

<div align="center">

Sistema de combate com scaling de dano e XP por nível integrado a MMOCore e MythicMobs

![Java](https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Minecraft](https://img.shields.io/badge/Minecraft-1.21.10-62B47A?style=for-the-badge&logo=minecraft&logoColor=white)
![MMOCore](https://img.shields.io/badge/Integrado-MMOCore-blue?style=for-the-badge)
![MythicMobs](https://img.shields.io/badge/Integrado-MythicMobs-blue?style=for-the-badge)
![NemonicOrb](https://img.shields.io/badge/Integrado-NemonicOrb-purple?style=for-the-badge)
![License](https://img.shields.io/badge/License-Propriet%C3%A1rio-red?style=for-the-badge)

</div>

---

## O que é?

Plugin de combate para servidores RPG que escala **dano e XP com base no nível** do jogador e do mob. Integrado com MMOCore (níveis de jogador), MythicMobs (níveis e XP de mobs) e NemonicOrb (stats em arcos vanilla).

---

## Funcionalidades

### XP por Nível
- XP ganho por kill calculado pelo ratio `nivel_mob / nivel_jogador`
- Quanto mais próximo do nível do mob, mais XP proporcional
- XP customizável por tipo de mob via `mobs.yml`
- Suporte a multiplicadores de elite por mob

### Dano Jogador → Mob
- Scaling por `(nivel_jogador / nivel_mob) ^ 0.5`, com clamp configurável
- **Melee** processado em `LOWEST` — lê o `attack-damage` já aplicado pelo MMOItems como atributo Minecraft
- **Ranged** processado em `HIGH` — depois do MythicLib aplicar os stats do item em `NORMAL`
- Hit melee com arco ou crossbow na mão é cancelado automaticamente
- **NemonicOrb:** stats do JSON `NEMONICORB_MODS` (attack-damage, weapon-damage, projectile-damage, elementais) somados ao dano da flecha antes do ratio — compensando o fato de que o `ElementalEffectListener` do NemonicOrb ignora projéteis

### Dano Mob → Jogador
- Scaling por `(nivel_mob / nivel_jogador) ^ expoente`, com clamp configurável
- Bases separadas para melee e ranged, ambas configuráveis

### Debug & Simulação
- Logs com rate limiting configurável para não spammar console
- Comando `/nemoniccombat simulate` simula dano e XP para qualquer combinação de níveis

---

## Requisitos

| Dependência | Obrigatório | Uso |
|---|---|---|
| Paper 1.21.10 | Sim | API base |
| Java 21 | Sim | Compilação e runtime |
| MythicLib 1.7.1+ | Sim | Leitura de stats de armas registradas |
| PlaceholderAPI | Sim | Leitura de nível do jogador via MMOCore |
| MMOCore | Sim | Provedor de níveis de jogador (via PAPI) |
| MMOItems | Não | Stats de armas registradas (processados pelo MythicLib) |
| MythicMobs 5.x | Não | Níveis de mobs customizados e XP por mob |
| NemonicOrb | Não | Stats de orbs em arcos vanilla (`NEMONICORB_MODS`) |

---

## Instalação

1. Instale as dependências obrigatórias
2. Coloque o `.jar` em `plugins/`
3. Reinicie o servidor
4. Edite `plugins/NemonicCombat/config.yml` e `plugins/NemonicCombat/mobs.yml`
5. Use `/nemoniccombat reload` para aplicar mudanças sem reiniciar

---

## Comandos

Todos os comandos requerem a permissão `nemoniccombat.admin`.

| Comando | Descrição |
|---|---|
| `/nemoniccombat reload` | Recarrega `config.yml` e `mobs.yml` |
| `/nemoniccombat debug <on\|off>` | Ativa/desativa logs de debug (dano e XP) |
| `/nemoniccombat status` | Exibe métricas de uptime, hits e XP distribuído |
| `/nemoniccombat status reset` | Reseta as métricas |
| `/nemoniccombat simulate <mobLv> <playerLv>` | Simula dano e XP para os níveis dados |

### Exemplo de saída do `simulate`

```
[Simulate] Mob Lv.50 vs Player Lv.30
  Mob→Player Melee : 60.0×1.40 = 84.0 dmg
  Mob→Player Ranged: 20.0×1.40 = 28.0 dmg
  Player→Mob ratio : ×0.78 (clamp 0.7–1.5)
  XP ratio         : ×1.842 (clamp 0.25–3.0)
  XP exemplos (base × xp-ratio × elite | cap 5000):
    zombie    base=50  → 92 xp
    enderman  base=200 → 368 xp
    warden    base=500 ×2.0 → 1842 xp
```

### Logs de debug em combate

```
[NemoPDmg] Jogador Lv.30 -> Zombie Lv.50 | melee | ratio=0.78 | extra=0.0 | damage=6.2
[NemoPDmg] Jogador Lv.30 -> Zombie Lv.50 | ranged | ratio=0.78 | extra=43.5 | damage=40.0
[NemoMDmg] Zombie Lv.50 -> Jogador Lv.30 | melee | ratio=1.40 | damage=84.0
```

---

## Permissões

| Permissão | Padrão | Descrição |
|---|---|---|
| `nemoniccombat.admin` | OP | Acesso a todos os comandos |

---

## Licença

Software proprietário. Redistribuição, cópia, modificação ou uso sem autorização explícita do autor são proibidos. A licença é concedida individualmente por servidor.
