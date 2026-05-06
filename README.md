# NemonicCombat

<div align="center">

Sistema avançado de combate com XP progressivo integrado a MMOCore

![Java](https://img.shields.io/badge/Java-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Minecraft](https://img.shields.io/badge/Minecraft-62B47A?style=for-the-badge&logo=minecraft&logoColor=white)
![MMOCore](https://img.shields.io/badge/Integrado-MMOCore-blue?style=for-the-badge)
![License](https://img.shields.io/badge/License-MIT-green?style=for-the-badge)

</div>

---

## 🎯 O que é?

Sistema completo de combate para Minecraft que calcula ganho de XP baseado em **distância do spawn** e **level do jogador**. Integrado totalmente com **MMOCore**, com suporte a dano ranged vs melee, customizável para qualquer playstyle.

---

## ⚔️ Funcionalidades Principais

### 🎖️ XP Progressivo
- 📍 **Ganho de XP por Distância:** Quanto mais longe do spawn, mais XP
- 📊 **Escala por Level:** XP aumenta conforme seu level cresce
- 🎯 **Rastreamento em Tempo Real:** Veja seu progresso enquanto caça

### 💥 Sistema de Dano Avançado

#### Jogador → Mob
- 🗡️ **Dano Melee:** Customizável por arma/tipo
- 🏹 **Dano Ranged:** Sistema separado para arcos e projecteis
- ⚙️ **Modificadores:** Multiplique dano por level, equipamento, buffs

#### Mob → Jogador
- 🛡️ **Dano Recebido:** Totalmente configurável por tipo de mob
- 📉 **Escala de Dificuldade:** Ajuste baseado em distância do spawn
- 🎯 **Proteção por Armor:** Considera armadura do jogador

### 🔧 Customização Total
- ⚙️ **Config YAML:** Edite tudo sem tocar em código
- 🎨 **Multiplicadores:** Ajuste dano, XP, cooldowns
- 📍 **Zonas de Spawn:** Define raio de proteção e bônus de distância

---

## 📦 Requisitos

- **Minecraft:** 1.21+
- **Plugin:** [MMOCore]([https://www.spigotmc.org/resources/mmocore.2061/](https://www.spigotmc.org/resources/%E2%AD%90-mmocore-%E2%AD%90-classes-skills-levels-skill-trees-professions-mana-waypoints.70575/))
- **Java:** 11+

---

## 🛠️ Instalação

1. Certifique-se que **MMOCore está instalado**
2. Baixe o `.jar` do NemonicCombat
3. Coloque em `plugins/`
4. Reinicie: `/reload confirm`
5. Edite `plugins/NemonicCombat/config.yml`

---
## 📄 Licença
Este plugin é um software proprietário. É proibida a redistribuição, cópia, modificação ou uso sem autorização explícita do autor. A licença é concedida individualmente por servidor.
