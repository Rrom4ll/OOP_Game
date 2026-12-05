# Class, Method และ Object ของเกม The Sunken Ward

อ้างอิงโค้ดในโปรเจกต์ ณ วันที่ 5 ธันวาคม 2026 สำหรับเกม Swing ด่านแรก และระบบ Terminal ที่ยังอยู่ในโปรเจกต์

เอกสารนี้ครอบคลุมไฟล์ Java ใน `src/` ทั้งหมด 38 ไฟล์ มี class 34 ตัว และ enum 4 ตัว รวมถึงชนิดข้อมูลที่ประกาศซ้อนภายในอีก 17 ตัว และ class ทดสอบใน `test/` อีก 4 ตัว เมธอดที่ทำงานใกล้เคียงกันถูกรวมไว้ในแถวเดียว โดยแยกเมธอดภายใน (`private`) ออกจากเมธอดที่ส่วนอื่นเรียกใช้ได้

## 1. วิธีอ่าน Class, Subclass และ Object

| คำ | ความหมาย | ตัวอย่างจริงในเกม |
|---|---|---|
| Class | แบบที่กำหนดข้อมูลและพฤติกรรมของสิ่งหนึ่ง | `Armor` กำหนดว่าเกราะมีโบนัส DEF และสวมได้ |
| Superclass | คลาสแม่ที่คลาสอื่นสืบทอด | `Item` เป็นคลาสแม่ของไอเทม |
| Subclass | คลาสลูกที่เขียน `extends` คลาสแม่ | `Armor extends Item` |
| Object / Instance | สิ่งที่สร้างขึ้นจากคลาส เช่น ด้วย `new` | `new Armor("Leather Armor", 'A', 2)` |
| Constructor | ส่วนที่ใช้กำหนดค่าเริ่มต้นตอนสร้างออบเจ็กต์ ไม่มีชนิดข้อมูลคืนค่า | `Armor(String name, char symbol, int defenseBonus)` |
| Method | พฤติกรรมที่เรียกให้คลาสหรือออบเจ็กต์ทำงาน | `useFromInventory(Player)` ใช้หรือสวมไอเทม |
| Nested type | class, enum, interface หรือ record ที่ประกาศอยู่ภายในอีกคลาสหนึ่ง | `Presentation.EnemyVisual` อยู่ภายใน `Presentation` |
| Enum | ชนิดข้อมูลที่กำหนดค่าที่เลือกได้ไว้ล่วงหน้า | `Direction.NORTH`, `GameMode.EXPLORE` |

ตัวอย่างที่ต้องแยกให้ชัด: **`Item` เป็น superclass, `Armor` เป็น subclass และ `Leather Armor` เป็นชื่อของ object ที่มีชนิดเป็น `Armor`** ส่วน `Iron Sword` เป็น object ของ `Weapon` และ Goblin ทั้ง 6 ตัวเป็น object ของ `Enemy`

```java
// โค้ดสร้างจริงใน constructor ของ DungeonMap
placeFloorItem(8, 13, new Armor("Leather Armor", 'A', 2));
```

ออบเจ็กต์เกราะข้างต้นถูกเก็บใน `floorItems[13][8]` เมื่อเก็บขึ้นมาจะย้าย reference ไปอยู่ใน inventory และเมื่อสวม `Player.equippedArmor` จะอ้างถึงเกราะชิ้นเดิม

### ความสัมพันธ์แบบสืบทอดที่มีอยู่จริง

```mermaid
classDiagram
    Item <|-- Weapon
    Item <|-- Armor
    Item <|-- Potion
    Item <|-- ManaPotion
    Item <|-- KeyItem
    Skill <|-- AttackBoostSkill
    JFrame <|-- GameWindow
    JPanel <|-- GamePanel
    BeatListener <|.. GameController
    class Item {
        <<abstract>>
        +getSummary() String
        +useFromInventory(Player) String
    }
    class BeatListener {
        <<interface>>
    }
```

`BeatListener` ในภาพคือ `GameAnimator.BeatListener` โดย `GameController` ใช้ `implements` เพื่อรับ callback ส่วน `JFrame` และ `JPanel` มาจาก Java Swing คลาสที่เขียนเองในโปรเจกต์ซึ่งมี subclass โดยตรงคือ `Item` และ `Skill` ส่วน `ManaPotion` สืบทอด `Item` โดยตรง แยกจาก `Potion` ซึ่งฟื้น HP

การที่ `Game` มี `Player` และ `DungeonMap` หรือ `Player` มีไอเทม เป็นความสัมพันธ์แบบมีออบเจ็กต์อยู่ภายใน ไม่ใช่การสืบทอด เช่นเดียวกับ nested type ซึ่งไม่ได้เป็น subclass ของคลาสที่ครอบมันโดยอัตโนมัติ ไม่แจกแจงเมธอดมาตรฐานที่สืบทอดจาก Java เช่น `Object.getClass()` ในแต่ละหัวข้อ

## 2. รายชื่อ Class และ Enum ทั้งหมดใน src

ชื่อ `Main` มี 2 ตัว จึงระบุ package เพื่อแยกกัน

| Class / Enum | ชนิด / ความสัมพันธ์ | หน้าที่ | ไฟล์ |
|---|---|---|---|
| `Main` | class, default package | ทางเข้าเกมสำหรับ IDE ส่งต่อไป Swing | [Main.java](../src/Main.java) |
| `dungeon.Game` | class | คุมกติกาและสถานะเกม | [Game.java](../src/dungeon/Game.java) |
| `dungeon.Player` | class | ข้อมูลผู้เล่น สถานะ กระเป๋า และอุปกรณ์ | [Player.java](../src/dungeon/Player.java) |
| `dungeon.Enemy` | class | ข้อมูลศัตรู HP และรางวัล EXP | [Enemy.java](../src/dungeon/Enemy.java) |
| `dungeon.Item` | abstract class; ลูกคือ `Weapon`, `Armor`, `Potion`, `ManaPotion`, `KeyItem` | สัญญาการทำงานร่วมกันของไอเทม | [Item.java](../src/dungeon/Item.java) |
| `dungeon.Weapon` | class extends `Item` | อาวุธเพิ่ม ATK | [Weapon.java](../src/dungeon/Weapon.java) |
| `dungeon.Armor` | class extends `Item` | เกราะเพิ่ม DEF | [Armor.java](../src/dungeon/Armor.java) |
| `dungeon.Potion` | class extends `Item` | ยาฟื้น HP | [Potion.java](../src/dungeon/Potion.java) |
| `dungeon.ManaPotion` | class extends `Item` | ยาฟื้น Mana ตามค่าของแต่ละขวด | [ManaPotion.java](../src/dungeon/ManaPotion.java) |
| `dungeon.Skill` | abstract class; ลูกคือ `AttackBoostSkill` | ข้อมูลและสัญญาการทำงานของสกิล | [Skill.java](../src/dungeon/Skill.java) |
| `dungeon.AttackBoostSkill` | class extends `Skill` | สกิลเพิ่ม ATK ในการโจมตีครั้งถัดไป | [AttackBoostSkill.java](../src/dungeon/AttackBoostSkill.java) |
| `dungeon.PendingSkillEffect` | class | เอฟเฟกต์ที่เปิดใช้และรอการโจมตี | [PendingSkillEffect.java](../src/dungeon/PendingSkillEffect.java) |
| `dungeon.SkillCatalog` | utility class | รายการสกิลทั้งหมดและการค้นด้วย ID | [SkillCatalog.java](../src/dungeon/SkillCatalog.java) |
| `dungeon.KeyItem` | class extends `Item` | กุญแจสำหรับชนิดประตูที่ตรงกัน | [KeyItem.java](../src/dungeon/KeyItem.java) |
| `dungeon.Door` | class | ประตูและสถานะเปิด/ล็อก | [Door.java](../src/dungeon/Door.java) |
| `dungeon.DungeonMap` | class | แผนที่ สิ่งของ ศัตรู ประตู และพื้นที่ค้นพบ | [DungeonMap.java](../src/dungeon/DungeonMap.java) |
| `dungeon.Direction` | enum | ทิศและการหมุน | [Direction.java](../src/dungeon/Direction.java) |
| `dungeon.GameMode` | enum | โหมดของกติกาเกม | [GameMode.java](../src/dungeon/GameMode.java) |
| `dungeon.Main` | class | ทางเข้าเกมแบบ Terminal | [Main.java](../src/dungeon/Main.java) |
| `dungeon.Renderer` | class | สร้างเฟรม ASCII สำหรับ Terminal | [Renderer.java](../src/dungeon/Renderer.java) |
| `dungeon.RenderSize` | enum | ขนาดเฟรม Terminal | [RenderSize.java](../src/dungeon/RenderSize.java) |
| `dungeon.TerminalDisplay` | class | พิมพ์เฟรมและจัดการ ANSI | [TerminalDisplay.java](../src/dungeon/TerminalDisplay.java) |
| `dungeon.SpriteLibrary` | utility class | เก็บภาพ ASCII ของ Terminal | [SpriteLibrary.java](../src/dungeon/SpriteLibrary.java) |
| `dungeon.swing.SwingMain` | utility class | เริ่มหน้าต่าง Swing บน EDT | [SwingMain.java](../src/dungeon/swing/SwingMain.java) |
| `dungeon.swing.GameWindow` | class extends `JFrame` | หน้าต่างหลักของเกม | [GameWindow.java](../src/dungeon/swing/GameWindow.java) |
| `dungeon.swing.GamePanel` | class extends `JPanel` | พื้นที่วาดเกมและรับ input | [GamePanel.java](../src/dungeon/swing/GamePanel.java) |
| `dungeon.swing.GameController` | class implements `GameAnimator.BeatListener` | ประสาน input, core, animation และ UI | [GameController.java](../src/dungeon/swing/GameController.java) |
| `dungeon.swing.ActionOutcome` | class | ผลก่อนและหลังคำสั่งหนึ่งครั้ง | [ActionOutcome.java](../src/dungeon/swing/ActionOutcome.java) |
| `dungeon.swing.GameAnimator` | class | จังหวะภาพ กล้อง และการต่อสู้ | [GameAnimator.java](../src/dungeon/swing/GameAnimator.java) |
| `dungeon.swing.Presentation` | class | ข้อมูลภาพที่ renderer ใช้อ่าน | [Presentation.java](../src/dungeon/swing/Presentation.java) |
| `dungeon.swing.MessageFeed` | class | ข้อความแจ้งเตือนและประวัติ Log | [MessageFeed.java](../src/dungeon/swing/MessageFeed.java) |
| `dungeon.swing.OverlayMode` | enum | หน้าจอย่อยที่ UI กำลังเปิด | [OverlayMode.java](../src/dungeon/swing/OverlayMode.java) |
| `dungeon.swing.OverlayRenderer` | class | วาดหน้าจอย่อยและพื้นที่คลิก | [OverlayRenderer.java](../src/dungeon/swing/OverlayRenderer.java) |
| `dungeon.swing.SceneRenderer` | class | วาดฉาก ASCII มุมมองบุคคลที่หนึ่ง | [SceneRenderer.java](../src/dungeon/swing/SceneRenderer.java) |
| `dungeon.swing.AsciiArt` | utility class, package-private | เก็บภาพและหน้ากากสีของ Swing | [AsciiArt.java](../src/dungeon/swing/AsciiArt.java) |
| `dungeon.swing.ScenePalette` | utility class, package-private | คำนวณสี วัสดุ และหมอกตามระยะ | [ScenePalette.java](../src/dungeon/swing/ScenePalette.java) |
| `dungeon.swing.UiTheme` | utility class | ฟอนต์ สี และตัวช่วยวาด UI | [UiTheme.java](../src/dungeon/swing/UiTheme.java) |
| `dungeon.swing.SoundManager` | class implements `AutoCloseable` | เล่นเสียงพื้นหลังและเอฟเฟกต์ของ Swing | [SoundManager.java](../src/dungeon/swing/SoundManager.java) |

## 3. คลาสไอเทม: Item และ Subclass

### 3.1 Item — คลาสแม่ของไอเทม

เก็บ `name`, `symbol` และ `kind` เป็นข้อมูลร่วมของไอเทมทุกชนิด มี constructor แบบ `protected Item(String name, char symbol, String kind)` และเป็น `abstract` จึงสร้างด้วย `new Item(...)` โดยตรงไม่ได้

| Method | สิ่งที่ทำได้ |
|---|---|
| `getName()` | อ่านชื่อไอเทม เช่น `Leather Armor` |
| `getSymbol()` | อ่านสัญลักษณ์บนแผนที่ เช่น `'A'` |
| `getKind()` | อ่านประเภทสำหรับเลือกภาพ เช่น `armor`, `sword`, `potion`, `key` |
| `getSummary()` | abstract method ให้คลาสลูกคืนคำอธิบายสั้น ๆ |
| `useFromInventory(Player player)` | abstract method ให้คลาสลูกกำหนดผลเมื่อเลือกใช้จากกระเป๋า และคืนข้อความผลลัพธ์ |

**Subclass โดยตรง:** `Weapon`, `Armor`, `Potion`, `ManaPotion`, `KeyItem` โดยทุกคลาสลูกสืบทอด `getName()`, `getSymbol()` และ `getKind()` และ override อีก 2 เมธอดตามชนิดไอเทม

### 3.2 Weapon — อาวุธ

Constructor: `Weapon(String name, char symbol, int attackBonus)` ส่ง `kind = "sword"` ให้ `Item`

| Method | สิ่งที่ทำได้ |
|---|---|
| `getAttackBonus()` | อ่านโบนัส ATK ของอาวุธ |
| `getSummary()` | คืนข้อความ เช่น `ATK +5` |
| `useFromInventory(Player player)` | สลับสวม/ถอดด้วยปุ่มเดิม: สวมผ่าน `player.equipWeapon(this)` หรือถอดผ่าน `player.equipWeapon(null)` โดยอาวุธยังอยู่ในกระเป๋า |

**Object ในด่าน:** `Iron Sword` 1 ชิ้น, ATK +5, พิกัด `(3,15)` เก็บแล้วต้องสวมเองผ่าน inventory

### 3.3 Armor — เกราะ

Constructor: `Armor(String name, char symbol, int defenseBonus)` ส่ง `kind = "armor"` ให้ `Item`

| Method | สิ่งที่ทำได้ |
|---|---|
| `getDefenseBonus()` | อ่านโบนัส DEF ของเกราะ |
| `getSummary()` | คืนข้อความ เช่น `DEF +2` |
| `useFromInventory(Player player)` | สลับสวม/ถอดด้วยปุ่มเดิม: สวมผ่าน `player.equipArmor(this)` หรือถอดผ่าน `player.equipArmor(null)` โดยเกราะยังอยู่ในกระเป๋า |

**Object ในด่าน:** `Leather Armor` 1 ชิ้น, DEF +2, พิกัด `(8,13)` เก็บแล้วต้องสวมเองผ่าน inventory

### 3.4 Potion — ยาฟื้น HP

Constructor: `Potion(String name, char symbol, int healAmount)` ส่ง `kind = "potion"` ให้ `Item`

| Method | สิ่งที่ทำได้ |
|---|---|
| `getHealAmount()` | อ่านจำนวน HP สูงสุดที่ยาขวดนี้ฟื้นได้ |
| `getSummary()` | คืนข้อความ เช่น `Heals 10 HP` |
| `useFromInventory(Player player)` | ตรวจ HP แล้วเรียก `player.heal(healAmount)`; ถ้าฟื้นได้จริงจึงนำขวดนี้ออกด้วย `player.removeItem(this)` |

**Object ในด่าน:** `Healing Potion` 4 ขวด แยกเป็นคนละออบเจ็กต์ แม้ชื่อและค่าจะเหมือนกัน แต่ละขวดฟื้นได้สูงสุด 10 HP โดยไม่เกิน Max HP ถ้า HP เต็มจะไม่ใช้ขวด

### 3.5 KeyItem — กุญแจ

Constructor: `KeyItem(String name, char symbol, String keyType, String doorName)` ส่ง `kind = "key"` ให้ `Item`

| Method | สิ่งที่ทำได้ |
|---|---|
| `getKeyType()` | อ่านชนิดกุญแจ เช่น `copper` |
| `getDoorName()` | อ่านชื่อประตูที่ใช้กุญแจนี้ |
| `getSummary()` | คืนข้อความว่าปลดล็อกประตูใดได้ |
| `useFromInventory(Player player)` | แสดงวิธีใช้กุญแจ โดยให้หันหาประตูแล้วกด W; การเลือกดูในกระเป๋าไม่ใช้กุญแจ |

**Object ในด่าน:** `Copper Key`, `Silver Key`, `Iron Key` อย่างละ 1 ดอก การตรวจและใช้กุญแจเพื่อเปิดประตูจริงทำใน `Game.resolveForward()`

## 4. คลาสกติกา ตัวละคร และโลก

### 4.1 Player — ผู้เล่น

Constructor: `Player(int startX, int startY, Direction startDirection)` ใช้สร้างผู้เล่นใน `Game.reset()` ค่าเริ่มต้นคือ Level 1, HP 20/20, Mana 10/10, EXP 0, WP 0, ATK 2, DEF 0, กระเป๋าว่าง และยังไม่สวมอุปกรณ์หรือเรียนสกิล

| Method | สิ่งที่ทำได้ |
|---|---|
| `getX()`, `getY()`, `getDirection()` | อ่านตำแหน่งและทิศ |
| `setPosition(int x, int y)` | กำหนดพิกัดใหม่ โดยการตรวจทางเดินเป็นหน้าที่ของ `Game` |
| `turnLeft()`, `turnRight()` | เปลี่ยนทิศผ่าน `Direction` |
| `getLevel()`, `getHp()`, `getMaxHp()`, `getExp()` | อ่านสถานะตัวละคร |
| `getExpThreshold()` | คืน EXP ที่ใช้ขึ้นเลเวล: `10 + 5 × (level - 1)` |
| `getBaseAttack()` | คืน ATK พื้นฐาน: `2 + (level - 1)` |
| `getAttack()` | คืน ATK พื้นฐานรวมโบนัสอาวุธที่สวม |
| `getDefense()` | คืน DEF จากเกราะที่สวม หรือ 0 เมื่อไม่มีเกราะ |
| `getEquippedWeapon()`, `getEquippedArmor()` | อ่านออบเจ็กต์อุปกรณ์ที่สวมอยู่ |
| `isAlive()` | ตรวจว่า HP มากกว่า 0 หรือไม่ |
| `getInventory()` | คืนรายการไอเทมในรูปแบบอ่านอย่างเดียว |
| `addItem(Item item)` | เพิ่มไอเทมที่ไม่ใช่ `null` เข้ากระเป๋า |
| `removeItem(Item item)` | นำไอเทมออก และคืนว่านำออกสำเร็จหรือไม่ |
| `equipWeapon(Weapon weapon)`, `equipArmor(Armor armor)` | เปลี่ยน reference ของอาวุธหรือเกราะที่สวม |
| `takeDamage(int rawDamage)` | ลด HP และคืน HP ที่เสียจริง; เมธอดนี้รับความเสียหายที่คำนวณแล้ว ไม่หัก DEF ซ้ำ |
| `heal(int amount)` | ฟื้น HP ไม่เกิน Max HP และคืนจำนวนที่ฟื้นจริง; ไม่ฟื้นผู้เล่นที่ตายแล้ว |
| `gainExp(int amount)` | รับ EXP และขึ้นเลเวลได้หลายครั้ง คืนจำนวนเลเวลที่เพิ่ม แต่ละครั้งเพิ่ม Max HP 5, ATK พื้นฐาน 1, Max Mana 2, ฟื้น Mana 5 และให้ WP 1 โดย HP ปัจจุบันคงเดิม |
| `findKey(String keyType)` | ค้นกุญแจชนิดที่ตรงกันโดยไม่สนตัวพิมพ์เล็ก/ใหญ่ |
| `consumeKey(String keyType)` | ค้นและนำกุญแจชนิดนั้นออก 1 ดอก แล้วคืนออบเจ็กต์กุญแจ |
| `countKeys(String keyType)` | นับกุญแจชนิดที่ระบุ |
| `getMana()`, `getMaxMana()`, `getWishdomPoints()` | อ่าน Mana ปัจจุบัน ค่าสูงสุด และ WP |
| `restoreMana(int amount)`, `spendMana(int amount)` | ฟื้นไม่เกิน Max Mana หรือใช้ Mana เมื่อมีพอและยังมีชีวิต |
| `addWishdomPoints(int amount)` | เพิ่ม WP ที่เป็นบวกให้ผู้เล่นที่ยังมีชีวิต |
| `getAvailableSkills()`, `getLearnedSkills()` | คืนรายการตาม Level ที่ถึง หรือรายการที่เรียนแล้ว |
| `hasLearnedSkill(Skill skill)`, `hasViewedSkill(Skill skill)`, `markSkillViewed(Skill skill)` | ตรวจการเรียน/อ่าน Detail และทำเครื่องหมายว่าอ่านแล้วเพื่อเอา `[NEW]` ออก |
| `learnSkill(Skill skill)`, `activateSkill(Skill skill)` | ตรวจ Level/WP/การเรียน และหัก WP เพื่อเรียน หรือหัก Mana เพื่อเตรียมเอฟเฟกต์ |
| `getPendingSkillEffect()`, `getPendingAttackBonus()`, `getAttackDisplay()` | อ่านเอฟเฟกต์ โบนัส และข้อความ ATK เช่น `8 (+5)` โดยไม่ใช้บัฟหมด |
| `consumePendingAttackBonus()` | คืนโบนัสที่รอใช้แล้วล้างเอฟเฟกต์ ให้ core เรียกเมื่อตีศัตรูมีชีวิตจริงเท่านั้น |

**Object หลัก:** field `Game.player` เริ่มที่ `(3,21)` หัน `Direction.NORTH` แต่ละครั้งที่ reset จะสร้าง `Player` ใหม่

### 4.2 Enemy — ศัตรู

Constructor: `Enemy(int x, int y, String name, int maxHp, int attack, int expReward)` เก็บพิกัดคงที่ ชื่อ HP, ATK และรางวัล

| Method | สิ่งที่ทำได้ |
|---|---|
| `getX()`, `getY()`, `getName()` | อ่านพิกัดและชื่อ |
| `getMaxHp()`, `getHp()`, `getAttack()`, `getExpReward()`, `getWpReward()` | อ่านค่าสถานะและรางวัล EXP/WP ที่กำหนดไว้ |
| `isAlive()` | ตรวจว่ายังมี HP |
| `takeDamage(int rawDamage)` | ลด HP และคืนความเสียหายจริง โดยไม่ลด HP ต่ำกว่า 0 |
| `claimReward()` | คืน `Enemy.Reward` ที่เก็บ EXP/WP พร้อมกันเมื่อตายแล้วได้ครั้งเดียว; ถ้ายังมีชีวิตหรือเคยรับแล้วให้รางวัล 0 |
| `claimExpReward()` | API สำหรับผู้เรียกเดิม คืนเฉพาะ EXP จาก `claimReward()` จึงใช้ร่วมกับ API ใหม่เพื่อรับซ้ำไม่ได้ |

**Object ในด่าน:** `Goblin 1` ถึง `Goblin 6` ทั้งหมดเป็น `Enemy` ไม่มีคลาส `Goblin` แยก แต่ละตัวมี HP 12, ATK 5, EXP 5 และ WP 1 constructor แบบเพิ่มพารามิเตอร์ `int wpReward` ใช้ตั้ง WP ของศัตรูแต่ละชนิดได้

### 4.3 Door — ประตู

Constructor: `Door(int x, int y, String name, char symbol, String requiredKeyType)` เริ่มต้นเป็นประตูล็อก

| Method | สิ่งที่ทำได้ |
|---|---|
| `getX()`, `getY()`, `getName()`, `getSymbol()` | อ่านพิกัด ชื่อ และสัญลักษณ์ |
| `getRequiredKeyType()` | อ่านชนิดกุญแจที่ประตูต้องใช้ |
| `isOpen()` | ตรวจว่าประตูเปิดแล้วหรือยัง |
| `matchesKey(KeyItem key)` | ตรวจว่ากุญแจตรงชนิดหรือไม่; เป็น API ที่มีอยู่ แต่เส้นทางเปิดประตูปัจจุบันให้ `Game` ค้นกุญแจผ่าน `Player.findKey()` |
| `unlock()` | เปลี่ยนประตูเป็นเปิดถาวร โดยไม่ตรวจหรือลบกุญแจเอง |

**Object ในด่าน:** `Copper Door`, `Silver Door`, `Iron Door` เป็นคนละออบเจ็กต์ของ `Door`

### 4.4 DungeonMap — แผนที่และสิ่งที่อยู่ในด่าน

Constructor: `DungeonMap()` สร้างแผนที่ขนาด 35 × 25 ช่อง มีช่องที่ไม่ใช่กำแพง 444 ช่อง พร้อมออบเจ็กต์ไอเทม 11 ชิ้น ประตู 3 บาน และศัตรู 6 ตัว

| Method | สิ่งที่ทำได้ |
|---|---|
| `inBounds(int x, int y)` | ตรวจพิกัดว่าอยู่ในขอบแผนที่ |
| `isWall(int x, int y)` | ตรวจผนัง โดยพิกัดนอกแผนที่ถือเป็นผนัง |
| `isSolidForRay(int x, int y)` | ตรวจสิ่งกีดขวางสายตา ได้แก่ผนังและประตูที่ยังปิด |
| `isStairs(int x, int y)` | ตรวจบันไดที่ `(28,3)` |
| `getDoorAt(int x, int y)`, `getDoors()` | ค้นประตูตามพิกัด หรืออ่านรายการประตูทั้งหมด |
| `getLivingEnemyAt(int x, int y)`, `getEnemies()` | ค้นศัตรูที่ยังมีชีวิตตามพิกัด หรืออ่านรายการศัตรูทั้งหมด |
| `getFloorItemAt(int x, int y)` | อ่านไอเทมบนพื้นโดยยังไม่เก็บ |
| `takeFloorItemAt(int x, int y)` | นำไอเทมออกจากพื้นแล้วคืนออบเจ็กต์นั้น ป้องกันการเก็บซ้ำ |
| `countRemainingFloorItems()` | นับไอเทมที่ยังอยู่บนพื้น |
| `getTraversableCellCount()` | อ่านจำนวนช่องทั้งหมดที่ไม่ใช่กำแพง |
| `isDiscovered(int x, int y)`, `getDiscoveredCount()` | ตรวจช่องที่สำรวจแล้วและนับจำนวนช่องที่ค้นพบ |
| `updateDiscovery(int px, int py, Direction facing)` | เปิดเผยช่องผู้เล่น ช่องรอบตัว 4 ทิศ และแนวตรงด้านหน้าสูงสุด 4 ช่อง โดยหยุดเมื่อพบสิ่งบังสายตา |
| `getZoneName(int x, int y)` | คืนชื่อบริเวณ เช่น `ENTRY / ARMORY`, `CISTERN / CRYPT`, `EAST WARD`, `DESCENT CHAMBER` |
| `describeAhead(int x, int y)` | อธิบายสิ่งที่พิกัดเป้าหมาย เช่น กำแพง ศัตรู ประตู บันได หรือไอเทม |

เมธอดภายใน: `placeFloorItem(int x, int y, Item item)` วางไอเทมโดยตรวจไม่ให้ทับกำแพงหรือนอกแผนที่ และ `markDiscovered(int x, int y)` บันทึกช่องที่ค้นพบ

**Object หลัก:** field `Game.map` เก็บออบเจ็กต์นี้ ส่วนไอเทมเก็บใน `floorItems[y][x]`, ประตูใน `doors` และศัตรูใน `enemies`

### 4.5 Game — ตัวคุมกติกาเกม

Constructor: `Game()` สร้างที่เก็บประวัติแล้วเรียก `reset()` คลาสนี้เป็นผู้ตัดสินการเดิน โจมตี เปิดประตู เก็บของ และจบเกม

| Method | สิ่งที่ทำได้ |
|---|---|
| `reset()` | สร้าง `DungeonMap` และ `Player` ใหม่ ล้างประวัติ ตั้ง `EXPLORE` และเริ่มเกม |
| `handleCommand(String rawInput)` | รับคำสั่งหนึ่งครั้งแล้วเลือกพฤติกรรมตามโหมด คืนว่าเกมยังทำงานอยู่หรือไม่; `null` หมายถึงจบ input และออก |
| `getMap()`, `getPlayer()`, `getMode()` | อ่านออบเจ็กต์โลก ผู้เล่น และโหมดปัจจุบัน |
| `isRunning()`, `isWon()`, `isGameOver()` | อ่านสถานะทำงาน ชนะ และแพ้ |
| `getCommandCount()` | อ่านจำนวนคำสั่งที่รับ |
| `getMessageLog()`, `getLastMessage()` | อ่านข้อความล่าสุด โดย log ของ core เก็บได้สูงสุด 8 รายการ |
| `getUnlockedDoorOrder()` | อ่านลำดับชนิดประตูที่เปิดแล้ว |
| `getDefeatedEnemyCoords()` | อ่านพิกัดศัตรูที่กำจัดแล้ว |
| `isFacingStairs()` | ตรวจว่าช่องด้านหน้าเป็นบันไดหรือไม่ |
| `toStateJson()` | สรุปสถานะเกมเป็น JSON สำหรับแสดงผลหรือตรวจสอบ ไม่ได้บันทึกลงไฟล์เอง |

| Method ภายใน | หน้าที่ |
|---|---|
| `handleExploreCommand(String cmd)` | จัดการ W, A, D, I, M, Q ระหว่างสำรวจ |
| `handleSkillCommand(String operation, String skillId)` | จัดการ VIEW, LEARN, CAST และตรวจเงื่อนไขสกิลจากสถานะจริง |
| `handleInventoryCommand(String cmd)` | ตรวจหมายเลขช่องแล้วเรียก `Item.useFromInventory(player)` |
| `handleMapCommand(String cmd)` | จัดการออกจากแผนที่หรือออกเกม |
| `handleEndScreenCommand(String cmd)` | จัดการเริ่มใหม่ด้วย R หรือออกด้วย Q หลังชนะ/แพ้ |
| `resolveForward()` | เรียงลำดับการกด W: ตีศัตรูติดกัน → ตรวจผนัง → เปิดประตูล็อก → เดิน → เก็บของ → ตรวจบันได |
| `resolveCombat(Enemy enemy)` | ผู้เล่นโจมตีก่อน ถ้าศัตรูตายให้ EXP; ถ้ายังไม่ตายให้สวนด้วย `max(1, enemy ATK - player DEF)` |
| `checkFacingStairsHint()` | เพิ่มข้อความเตือนเมื่อหันหาบันได |
| `addLog(String message)` | เพิ่มข้อความและจำกัดขนาด log |
| `capitalize(String s)` | เปลี่ยนอักษรตัวแรกเป็นตัวใหญ่ |
| `escapeJson(String s)` | จัดการอักขระพิเศษก่อนนำข้อความใส่ JSON |

**Object หลัก:** `GameController.game` ใน Swing หรือ local variable `game` ใน `dungeon.Main` สำหรับ Terminal การตีหรือเปิดประตูหนึ่งครั้งยังไม่ย้ายผู้เล่น ต้องกด W ถัดไปจึงเดินเข้าช่องนั้น

### 4.6 Direction — ทิศทาง (enum)

ค่าที่มี: `NORTH`, `EAST`, `SOUTH`, `WEST` แต่ละค่ามี ID, ค่าเคลื่อนที่ `dx/dy`, ชื่อทิศ และสัญลักษณ์ `^`, `>`, `v`, `<`

| Method | สิ่งที่ทำได้ |
|---|---|
| `getId()`, `getDx()`, `getDy()` | อ่าน ID ทิศและการเปลี่ยนพิกัด |
| `getLabel()`, `getMarker()` | อ่านชื่อและสัญลักษณ์ทิศ |
| `turnLeft()`, `turnRight()` | คืนค่าทิศหลังหมุน 90 องศา |
| `fromId(int id)` | static method แปลงเลขเป็นทิศ โดยปรับเลขให้วนอยู่ในช่วง 0–3 |

Constructor ภายใน enum: `Direction(int id, int dx, int dy, String label, char marker)` ใช้กำหนดข้อมูลของแต่ละค่าคงที่

### 4.7 GameMode — โหมดกติกา (enum)

ค่าที่มี: `EXPLORE`, `INVENTORY`, `MAP`, `VICTORY`, `GAME_OVER` ไม่มีเมธอดที่เขียนเพิ่มในไฟล์ ใช้กำหนดว่า `Game.handleCommand()` จะจัดการคำสั่งอย่างไร

## 5. คลาสหน้าต่างและการแสดงผล Swing

### 5.1 Main และ SwingMain — ทางเข้าเกม

| Class | Method | หน้าที่ / Object ที่สร้าง |
|---|---|---|
| `Main` ที่ `src/Main.java` | `main(String[] args)` | เรียก `dungeon.swing.SwingMain.main(args)` เพื่อให้กดรันจาก IDE ได้ |
| `dungeon.swing.SwingMain` | `main(String[] args)` | ตั้งค่าฟอนต์และ Look & Feel แล้วใช้ `SwingUtilities.invokeLater(...)` สร้าง local object `window = new GameWindow()` และแสดงหน้าต่าง |

ทั้งสองคลาสมี private constructor จึงใช้เป็นทางเข้าแบบ static โดยไม่สร้างออบเจ็กต์ของตัวมันเอง

### 5.2 GameWindow — หน้าต่างหลัก

สืบทอด `JFrame` มี constructor `GameWindow()` และ `GameWindow(GamePanel gamePanel)` แบบแรกจะสร้าง `GamePanel` ให้เอง

| Method | สิ่งที่ทำได้ |
|---|---|
| `getGamePanel()` | อ่าน panel ที่หน้าต่างกำลังแสดง |
| `closeCleanly()` | หยุด timer ล้างปุ่มที่ค้าง และปิดหน้าต่างด้วย `dispose()` |
| `configureInitialBounds()` — private | กำหนดขนาดและตำแหน่งกลางพื้นที่ทำงานของหน้าจอ |

**Object ที่ถืออยู่:** field `gamePanel` และ listener สำหรับเหตุการณ์เปิด ปิด และเปลี่ยน focus ของหน้าต่าง ดูเมธอดของ anonymous class ในหัวข้อ 8

### 5.3 GamePanel — พื้นที่วาดและรับ input

สืบทอด `JPanel` มี constructor `GamePanel()` และ `GamePanel(GameController controller)` สร้าง renderer และ Swing `Timer` ช่วงห่าง 33 ms เพื่ออัปเดตและวาดภาพ

| Method | สิ่งที่ทำได้ |
|---|---|
| `getController()`, `getGame()`, `getPresentation()`, `getSceneRenderer()` | อ่านออบเจ็กต์ที่ panel ใช้งาน |
| `startTimer()`, `stopTimer()`, `isTimerRunning()` | ควบคุมและตรวจ timer |
| `advanceSimulation(double dtSeconds)` | เดินเวลาจำลองและขอวาดใหม่ ใช้ตรวจโดยไม่ต้องรอ timer |
| `completeAnimations()` | เดินแอนิเมชันจนจบและขอวาดใหม่ |
| `addNotify()` | override เมธอด Swing เพื่อเริ่ม timer เมื่อ panel ถูกเชื่อมเข้าระบบแสดงผล |
| `removeNotify()` | override เพื่อหยุด timer และล้างปุ่มก่อนถอด panel |
| `computeSceneViewport(int w, int h)` | คำนวณกรอบฉากโดยเว้นพื้นที่แถบบนและ HUD ล่าง |
| `paintComponent(Graphics g)` — protected | override เพื่อวาดฉาก HUD ข้อความ และ overlay |

| Method ภายใน | หน้าที่ |
|---|---|
| `onTimerTick(ActionEvent e)` | คำนวณเวลาที่ผ่าน ส่งให้ controller แล้วขอวาดภาพ |
| `installKeyBindings()`, `bindLetterKey(...)`, `bindKey(...)` | ผูกปุ่มกด/ปล่อย รวมปุ่มตัวเลขและ Shift กับ action |
| `installListeners()` | ติดตั้ง listener ของ focus และเมาส์ |
| `updateCursor(Point pt)`, `handleMouseClick(Point pt, int clickCount)` | เปลี่ยนเคอร์เซอร์และเลือก callback ของพื้นที่ที่คลิก |
| `paintTopBar(...)`, `paintTopBarLinks(...)` | วาดข้อมูลชั้น ทิศ และลิงก์ Inventory/Map/Log |
| `paintContextHint(...)`, `paintToastStack(...)` | วาดคำแนะนำเป้าหมายและข้อความแจ้งเตือน |
| `paintBottomHud(...)`, `paintFlatBar(...)` | วาด HP, EXP, ค่าสถานะ และสรุปอุปกรณ์ |
| `drawFittedText(...)` | ตัดข้อความให้พอดีกับความกว้าง |

**Object ที่ถืออยู่:** `controller`, `sceneRenderer`, `overlayRenderer`, `frameTimer` และ `hitRegions` ซึ่งเป็นรายการ `OverlayRenderer.HitRegion`

### 5.4 GameController — ตัวประสานระบบ Swing

ใช้ `implements GameAnimator.BeatListener` มี constructor `GameController()` และ `GameController(Game game)` โดยแบบแรกสร้าง `Game` ใหม่ สร้าง `Presentation`, `GameAnimator` และ `MessageFeed` พร้อมลงทะเบียนตัวเองเป็น listener ของ animator

| Method | สิ่งที่ทำได้ |
|---|---|
| `getGame()`, `getPresentation()`, `getAnimator()`, `getMessageFeed()` | อ่านออบเจ็กต์ระบบที่ควบคุม |
| `getOverlay()`, `getSelectedInventoryIndex()`, `getPauseSelectionIndex()` | อ่านหน้าจอย่อยและรายการที่กำลังเลือก |
| `getJournalScrollFromBottom()`, `getLastInventoryFeedback()`, `getLastOutcome()` | อ่านตำแหน่งเลื่อน Log ข้อความใช้ของ และผลคำสั่งล่าสุด |
| `isQuitRequested()`, `getHeldKeyCount()`, `isKeyHeld(String keyId)` | ตรวจการขอออกและสถานะปุ่มค้าง |
| `setQuitHandler(Runnable quitHandler)` | ตั้ง callback สำหรับปิดหน้าต่าง |
| `onKeyPressed(String keyId)` | รับปุ่มกดและป้องกันการกดซ้ำจากปุ่มที่ยังไม่ปล่อย |
| `onKeyReleased(String keyId)`, `clearHeldKeys()` | ปล่อยสถานะปุ่มหนึ่งปุ่มหรือล้างทั้งหมด |
| `dispatchKey(String keyId)` | ส่งปุ่มไปยังหน้าจอที่กำลังเปิด และระงับ gameplay input ระหว่างแอนิเมชัน |
| `executeCoreAction(String cmd)` | เรียก `ActionOutcome.execute(...)` แล้วเริ่มแอนิเมชันและข้อความผลลัพธ์ |
| `toggleOverlay(OverlayMode target)` | เปิด/ปิด/สลับหน้าจอย่อย |
| `openInventory()`, `openMap()`, `openJournal()`, `openPause()` | เปิดหน้าจอแต่ละชนิด |
| `closeOverlay()` | ปิดหน้าจอย่อยที่ปิดได้ และกลับโหมด core ให้สอดคล้อง |
| `getInventoryDisplayOrder()` | คืน index ของไอเทมเรียงตามหมวด Weapon, Armor, Potion, Key โดยไม่เปลี่ยนเลขช่องในกระเป๋าจริง |
| `selectInventoryIndex(int index)`, `moveInventorySelection(int delta)` | เลือกรายการด้วย index เริ่มจาก 0 หรือเลื่อนตามลำดับหมวดที่แสดง |
| `useSelectedInventoryItem()`, `useInventorySlot(int oneBasedSlot)` | ใช้ไอเทมที่เลือกหรือระบุช่องด้วยเลขเริ่มจาก 1 |
| `scrollJournal(int deltaUp)` | เลื่อนประวัติ Log ภายในขอบเขต |
| `setPauseSelectionIndex(int index)`, `activatePauseOption(int index)` | เลือก/ทำคำสั่ง Resume, Restart, Quit ในเมนูพัก |
| `startAudio()`, `closeAudio()` | เริ่มและปิดระบบเสียงตามอายุหน้าต่างเกม |
| `isSoundMuted()`, `getSoundVolume()`, `toggleSoundMuted()`, `adjustSoundVolume(int delta)` | อ่านและปรับเสียงผ่านเมนูพัก |
| `restartGame()`, `requestQuit()` | เริ่มใหม่หรือเรียก callback เพื่อออกเกม |
| `tick(double dtSeconds)`, `completeAnimations()` | อัปเดต animator และข้อความ หรือเดินแอนิเมชันจนจบ |
| `getFrontContextHint()` | สร้าง `ContextHint` สำหรับศัตรู ประตู บันได หรือของในช่องหน้า; ถ้าไม่มีคำแนะนำคืน `null` |
| `describeItemDetails(Item item)` | สร้างรายละเอียดไอเทมโดยอิงค่าผู้เล่นและชนิดไอเทมจริง |
| `openSkills()` | เปิดหน้า Skill โดยยังไม่เลือกหรืออ่าน Detail อัตโนมัติ |
| `getSkillDisplayOrder()`, `getSelectedSkill()`, `getLastSkillFeedback()` | อ่านรายการที่ผ่าน Level โดยเรียง Active ก่อน Locked สกิลที่เลือก และข้อความผลลัพธ์ |
| `selectSkill(String id)`, `moveSkillSelection(int delta)` | เลือก Detail ด้วยการคลิกหรือคีย์บอร์ดและส่ง VIEW เพื่อเอา `[NEW]` ออก |
| `activateSelectedSkill()` | ส่ง LEARN หรือ CAST ตามสถานะเรียนแล้ว โดย core ตรวจ WP/Mana/บัฟก่อนเปลี่ยนข้อมูล |
| `onEnemyDefeatedBeat(ActionOutcome o)` | callback แสดง EXP และเลเวลตามจังหวะศัตรูตาย |
| `onPlayerCounterattackBeat(ActionOutcome o)` | callback แสดงความเสียหายจากการสวน และข้อความแพ้ถ้าผู้เล่นตาย |
| `onAnimationSequenceFinished(ActionOutcome outcome)` | callback ตรวจว่าควรเปิดหน้าจอจบเกมหรือยัง |

| Method ภายใน | หน้าที่ |
|---|---|
| `initializeSessionState()` | ตั้งค่าเริ่ม session และล้างข้อมูล UI |
| `handleExploreKey(...)`, `handleInventoryKey(...)`, `handleJournalKey(...)`, `handlePauseKey(...)` | แปลปุ่มตามหน้าจอ |
| `playActionSound(ActionOutcome outcome)` | ส่งเสียงตามผลการเดิน เปิดประตู ฟันดาบ ดื่มยา และเปิดใช้สกิล |
| `ensureCoreExploreBeforeSwitching()`, `isEndMode()` | จัดโหมด core ก่อนสลับ overlay และตรวจสถานะจบเกม |
| `clampInventorySelection()` | ปรับ index ของกระเป๋าให้อยู่ในช่วงหลังจำนวนของเปลี่ยน |
| `inventoryCategoryOrder(Item item)` | กำหนดลำดับหมวดไอเทมสำหรับการแสดงผล |
| `recordOutcomeMessages(ActionOutcome o)`, `kindForItem(Item item)` | เลือกข้อความและประเภทข้อความจากผลคำสั่ง |
| `syncEndOverlayIfReady()` | เปิด Victory/Game Over เมื่อจังหวะภาพพร้อม |

**Nested class:** `ContextHint` มี constructor `ContextHint(String title, String actionText, Color accentColor)` เก็บชื่อเป้าหมาย วิธีโต้ตอบ และสี ไม่มีเมธอดอื่นที่เขียนเพิ่ม

### 5.5 ActionOutcome — ผลลัพธ์ของหนึ่งคำสั่ง

เก็บ snapshot ก่อน/หลัง เช่น พิกัด ทิศ HP, EXP, อุปกรณ์ ผลการตี ประตู และการใช้ไอเทม เป็น fields แบบ `public final` รวม `unequipped` ที่บอกว่าคำสั่งนี้ถอดอุปกรณ์ มี private constructor สำหรับใส่ข้อมูลผลลัพธ์ ไม่สร้างจากภายนอกโดยตรง

| Method | สิ่งที่ทำได้ |
|---|---|
| `execute(Game game, String rawCommand)` | static method อ่านสถานะก่อน เรียก `Game.handleCommand()` หนึ่งครั้ง อ่านสถานะหลัง แล้วคืน `ActionOutcome` ใหม่ |
| `capitalize(String s)` | static method ปรับอักษรตัวแรกให้ใหญ่ |
| `isKeyItem(Item item)` | static method ตรวจว่าเป็น `KeyItem` |

**Nested enum `Type`:** `MOVED`, `TURNED_LEFT`, `TURNED_RIGHT`, `COMBAT`, `DOOR_UNLOCKED`, `DOOR_LOCKED`, `BUMPED_WALL`, `INVENTORY_ACTION`, `SKILL_ACTION`, `MODE_CHANGED`, `RESET`, `QUIT`, `NOOP` ไม่มีเมธอดที่เขียนเพิ่ม

**Object ที่เกิดขึ้น:** ผลลัพธ์แต่ละคำสั่งซึ่ง controller เก็บล่าสุดใน `lastOutcome` และ animator อ้างถึงระหว่างเล่นภาพ

### 5.6 GameAnimator — จังหวะภาพและการต่อสู้

Constructor: `GameAnimator(Presentation presentation)` ทำงานกับข้อมูลสำหรับแสดงผล ไม่หักเลือดหรือให้ EXP ใน core ซ้ำ

| Method | สิ่งที่ทำได้ |
|---|---|
| `setBeatListener(BeatListener listener)` | ตั้งผู้รับ callback ตามจังหวะภาพ |
| `getPresentation()`, `getPhase()` | อ่านข้อมูลภาพและช่วงแอนิเมชัน |
| `isAnimating()`, `isInputLocked()` | ตรวจว่ากำลังเล่นแอนิเมชันและล็อก input อยู่หรือไม่ |
| `isEndOverlayReady(Game game)` | ตรวจว่าภาพจบแล้วและพร้อมแสดงหน้าชนะ/แพ้ |
| `getDisplayedHp(Player)`, `getDisplayedMaxHp(Player)` | อ่าน HP ที่ควรแสดงตามจังหวะภาพ |
| `getDisplayedExp(Player)`, `getDisplayedLevel(Player)`, `getDisplayedExpThreshold(Player)` | อ่าน EXP/เลเวล/เกณฑ์ของ HUD ที่รอเปลี่ยนตามจังหวะ |
| `getDisplayedMana(Player)`, `getDisplayedMaxMana(Player)`, `getDisplayedWishdomPoints(Player)`, `getDisplayedPendingAttackBonus(Player)` | อ่านค่าทรัพยากรตามจังหวะ: โบนัสและฟื้น Mana ตอน impact, WP/Max Mana/ฟื้นจาก Level up ตอนศัตรูตาย |
| `getHpDamageFlash()`, `getHpHealFlash()` | อ่านความเข้มเอฟเฟกต์เสีย/ฟื้นเลือด |
| `getHpDeltaLabel()`, `getHpDeltaColor()`, `getHpDeltaOpacity()` | อ่านข้อความ สี และความทึบของตัวเลขเปลี่ยน HP |
| `syncImmediately(Game game)` | ตั้งกล้องและภาพให้ตรงกับสถานะจริงทันที พร้อมล้างแอนิเมชัน |
| `triggerHealFeedback(int restoredHp)` | เริ่มเอฟเฟกต์ฟื้น HP |
| `startOutcome(ActionOutcome outcome, Game game)` | เลือกแอนิเมชันตามผลคำสั่ง |
| `update(double dtSeconds, Game game)` | เดินเวลาภาพและเปลี่ยน phase |
| `completeAnimations(Game game)` | เดินเวลาเป็นช่วงเล็ก ๆ จนจบแอนิเมชัน ใช้ช่วยตรวจสอบ |
| `angleFor(Direction dir)`, `normalizeAngle(double angle)` | static methods แปลงทิศเป็นมุมและปรับช่วงมุม |

| Method ภายใน | หน้าที่ |
|---|---|
| `startMove(...)`, `startTurn(...)`, `startBump(...)`, `startDoorUnlock(...)`, `startCombat(...)` | เตรียมจุดเริ่ม/จุดจบและข้อมูลแอนิเมชันแต่ละชนิด |
| `enterPhase(Phase next, double duration)`, `setFloatingText(...)` | เปลี่ยนช่วงภาพและตั้งข้อความลอย |
| `updateMoveStep(...)`, `updateTurn(...)`, `updateBump(...)`, `updateDoorUnlock(...)`, `updateVictoryHold(...)` | อัปเดตภาพเดิน หมุน ชน เปิดประตู และรอก่อนแสดงชัยชนะ |
| `updateCombatWindup(...)`, `updateCombatImpact(...)` | อัปเดตการง้าง/ฟัน และแสดง HP ศัตรูหลังโดน |
| `updateCombatEnemyDeath(...)`, `updateCombatEnemyLunge(...)`, `updateCombatPlayerHurt(...)` | อัปเดตภาพตาย พุ่งสวน และผู้เล่นบาดเจ็บ |
| `finishSequence(Game game)` | จบชุดภาพ ปลดล็อก และแจ้ง listener |
| `lerp(...)`, `smoothstep(...)` | คำนวณค่าระหว่างต้น/ปลายและทำให้การเคลื่อนไหวต่อเนื่อง |

**Nested enum `Phase`:** `IDLE`, `MOVE_STEP`, `TURN`, `BUMP`, `DOOR_UNLOCK`, `VICTORY_HOLD`, `COMBAT_WINDUP`, `COMBAT_IMPACT`, `COMBAT_ENEMY_DEATH`, `COMBAT_ENEMY_LUNGE`, `COMBAT_PLAYER_HURT` ไม่มีเมธอดที่เขียนเพิ่ม

**Nested interface `BeatListener`:** กำหนด `onFootstepFinished(ActionOutcome)`, `onEnemyImpactBeat(ActionOutcome)`, `onEnemyDefeatedBeat(ActionOutcome)`, `onPlayerCounterattackBeat(ActionOutcome)` และ `onAnimationSequenceFinished(ActionOutcome)` โดย `GameController` เป็นผู้ implement เสียงเก็บของและเสียงโจมตีใช้จังหวะจาก callback เหล่านี้

### 5.7 Presentation — ข้อมูลสำหรับวาดภาพ

ไม่มีเมธอดที่เขียนเองในคลาสหลัก ใช้ default constructor `Presentation()` เก็บ fields เช่น `cameraX`, `cameraY`, `cameraAngle`, `timeSeconds`, `walkBob`, `swordSwing`, `playerHurt`, `combatEnemy` และข้อมูลข้อความลอย ให้ animator เปลี่ยนและ renderer อ่าน

**Object หลัก:** `GameController.presentation`

**Nested class `EnemyVisual`:** constructor `EnemyVisual(int x, int y, String name, int hp, int maxHp)` เก็บภาพสถานะศัตรูชั่วคราว พร้อม `opacity`, `recoil`, `lunge` สำหรับจังหวะตาย ถอย และพุ่ง ไม่มีเมธอดอื่นที่เขียนเพิ่ม ออบเจ็กต์นี้ไม่ใช่ศัตรูจริงในแผนที่

### 5.8 MessageFeed — ข้อความแจ้งเตือนและ Log

ใช้ default constructor `MessageFeed()` เก็บ toast ที่แสดงชั่วคราวได้ 4 ข้อความ และ Journal ได้ 250 รายการ toast อยู่ 4 วินาทีและค่อยจางช่วง 0.6 วินาทีท้าย

| Method | สิ่งที่ทำได้ |
|---|---|
| `clear()` | ล้าง toast และ Journal |
| `post(String text, Kind kind, int actionNumber)` | บันทึกข้อความลง Journal และแสดง toast |
| `recordJournalOnly(...)` | เก็บเฉพาะประวัติ |
| `addToastOnly(...)` | แสดงเฉพาะ toast โดยข้อความล่าสุดที่ซ้ำกันจะต่ออายุแทนการเพิ่มซ้ำ |
| `update(double dtSeconds)` | เพิ่มอายุ toast และลบรายการหมดเวลา |
| `getActiveToasts()`, `getJournalEntries()` | คืนรายการข้อความแบบอ่านอย่างเดียว |

**Nested class `Entry`:** constructor `Entry(String text, Kind kind, int actionNumber)` เก็บข้อความ ชนิด และเลขคำสั่ง มี `getAgeSeconds()` อ่านอายุ และ `getOpacity()` คำนวณความทึบของ toast โดย `post()` สร้าง entry ของ Journal และ toast แยกกัน

**Nested enum `Kind`:** `INFO`, `COMBAT_HIT`, `COMBAT_HURT`, `HEAL`, `EXP`, `KEY_GOLD`, `WARNING`, `EQUIP`, `VICTORY`, `GAME_OVER` ไม่มีเมธอดที่เขียนเพิ่ม

### 5.9 OverlayMode — หน้าจอย่อย (enum)

ค่าที่มี: `NONE`, `INVENTORY`, `SKILLS`, `MAP`, `JOURNAL`, `PAUSE`, `VICTORY`, `GAME_OVER` ไม่มีเมธอดที่เขียนเพิ่ม ต่างจาก `GameMode` ตรงที่ควบคุม UI รวมถึง Skill, Log และ Pause ซึ่งไม่ได้เป็นโหมดแยกของ core

### 5.10 OverlayRenderer — ตัววาดหน้าจอย่อย

ใช้ default constructor `OverlayRenderer()` ออบเจ็กต์อยู่ใน `GamePanel.overlayRenderer`

| Method | สิ่งที่ทำได้ |
|---|---|
| `paintOverlay(Graphics2D g2, int width, int height, GameController controller, Point hoverPoint, List<HitRegion> hitRegions)` | วาด overlay ตามโหมด พร้อมเติมรายการพื้นที่คลิก |

| Method ภายใน | หน้าที่ |
|---|---|
| `paintMinimalMap(...)`, `paintPlayerMapMarker(...)` | วาดพื้นที่ค้นพบ ภูมิประเทศ ประตู และตำแหน่ง/ทิศผู้เล่น |
| `paintInventory(...)` | วาดรายการของ รายละเอียด และปุ่มใช้/สวม |
| `paintInventoryItems(...)` | แบ่งรายการเป็น Weapon, Armor, Potion, Key แสดงหมวดที่ว่าง และเลื่อนรายการตามของที่เลือก พร้อมลงทะเบียนพื้นที่คลิก |
| `paintSkills(...)`, `paintSkillList(...)`, `paintSkillResourceBar(...)` | วาดหน้า Skill กลุ่ม Active/Locked ป้าย `[NEW]` Detail ปุ่ม Unlock/Use/In Use และหลอด HP/Mana โดยไม่เปลี่ยนสถานะอ่าน Detail ระหว่างวาด |
| `itemAccentColor(Item)`, `itemCategoryLabel(Item)`, `itemActionLabel(...)` | เลือกสี หมวดหมู่ และชื่อปุ่มตามไอเทม |
| `paintLog(...)`, `paintPause(...)` | วาดประวัติและเมนูพัก |
| `paintSoundControls(...)` | วาดปุ่มปิดหรือเปิดเสียง ตัวปรับระดับเสียง และป้ายเปอร์เซ็นต์ในเมนูพัก |
| `paintVictory(...)`, `paintGameOver(...)`, `paintEndCard(...)` | วาดผลจบเกมและปุ่มเริ่มใหม่/ออก |
| `modalRect(...)`, `isHovered(...)` | คำนวณกรอบหน้าต่างย่อยและตรวจเมาส์ชี้ |
| `drawCenteredString(...)`, `drawClippedString(...)` | วาดข้อความกึ่งกลางหรือตัดให้พอดี |

**Nested class `HitRegion`:** constructor `HitRegion(Rectangle bounds, Runnable onClick, Runnable onDoubleClick)` เก็บกรอบที่กดได้และ callback ไม่มีเมธอดอื่นที่เขียนเพิ่ม สร้างสำหรับปุ่ม รายการไอเทม และลิงก์บน HUD

### 5.11 SceneRenderer — ตัววาดฉากมุมมองบุคคลที่หนึ่ง

Constructor: `SceneRenderer()` วาดฉาก ASCII แบบมีสี กำแพง พื้น เพดาน ประตู คบไฟ ศัตรู ไอเทม บันได อาวุธ และเอฟเฟกต์ต่อสู้ โดยอิงกล้องใน `Presentation` พร้อม cache ภาพและสี

| Method | สิ่งที่ทำได้ |
|---|---|
| `paint(Graphics2D g, Rectangle viewport, Game game, Presentation p)` | จุดเรียกหลักสำหรับวาดฉากทั้งหมดลงกรอบที่กำหนด |

| Method ภายใน | หน้าที่ |
|---|---|
| `ensureGridMetrics(...)`, `computeHorizonRow(...)`, `computeZoomRows()` | เลือกฟอนต์ ขนาดช่องอักษร เส้นขอบฟ้า และขนาดฉายภาพ |
| `rebuildStaticWorld(...)` | สร้างภาพฉากส่วนคงที่และข้อมูลระยะบังวัตถุใหม่เมื่อจำเป็น |
| `sampleWall(...)`, `sampleDoor(...)`, `sampleFloor(...)`, `sampleCeiling(...)` | เลือกอักษรและสีของวัสดุแต่ละส่วนตามตำแหน่ง/ระยะ |
| `recordSconce(...)`, `drawAnimatedSconces(...)` | เก็บตำแหน่งคบไฟและวาดเปลวไฟเคลื่อนไหว |
| `drawWorldSprites(...)` | รวบรวม เรียง และวาดวัตถุที่มองเห็น |
| `addEnemySprite(...)`, `addItemSprite(...)`, `addStairsSprite(...)` | สร้างข้อมูล `WorldSprite` ของศัตรู ไอเทม และบันได |
| `renderContinuousEnemySprite(...)`, `enemyGlyphImage(WorldSprite ws)` | วาดศัตรูให้ขยายต่อเนื่องตามระยะ และสร้าง/อ่านภาพ glyph จาก cache |
| `renderWorldSprite(...)` | วาด sprite ในโลกโดยตรวจการบังกับฉาก |
| `drawForegroundAction(...)`, `drawEquippedSword(...)`, `drawUnarmedStrike(...)`, `renderForegroundSprite(...)` | วาดดาบหรือมือเปล่าตามจังหวะโจมตี |
| `drawEnemyLabels(...)`, `drawFloatingText(...)` | วาดชื่อ แถบ HP ศัตรู และตัวเลข/ข้อความลอย |
| `drawHurtVignette(...)` | วาดสีบริเวณขอบจอเมื่อผู้เล่นโดนโจมตี |
| `drawSingleGlyph(...)`, `flushColorRuns(...)`, `flushColorRunsRange(...)` | วาดอักษรเดี่ยวหรือรวมอักษรสีเดียวกันเป็นชุดเพื่อลดจำนวนการวาด |
| `cachedColor(int rgb)` | สร้างหรืออ่านออบเจ็กต์ `Color` ที่เก็บไว้ |
| `hasWallSconce(...)`, `computeDoorMask(DungeonMap map)` | ตัดสินตำแหน่งคบไฟและเข้ารหัสสถานะประตูสำหรับตรวจ cache |
| `quantizePose(double v)`, `frac(double x)`, `mixHash(...)` | ปรับความละเอียดค่ากล้อง หาส่วนทศนิยม และสร้างค่าใช้กับลวดลาย |
| `resolveMonoFamily()` | เลือกฟอนต์ monospaced ที่มีในเครื่อง |

**Nested types:**

| ชื่อ | ข้อมูล / Method / Object ที่ใช้ |
|---|---|
| `EnemyGlyphKey` | private record ใช้เป็น key ของ cache ประกอบด้วย `art`, `font`, `cellW`, `cellH`, `ascent`, `fog`, `flash`; มี constructor และ accessor เช่น `art()`, `font()`, `cellW()`, `cellH()`, `ascent()`, `fog()`, `flash()` รวมถึง `equals()`, `hashCode()`, `toString()` ที่ Java สร้างให้ |
| `WorldSprite` | private class เก็บ sprite ชนิด ระยะ ตำแหน่งบนจอ ความทึบ ชื่อ และ HP; ไม่มีเมธอดที่เขียนเพิ่ม สร้างใน `addEnemySprite()`, `addItemSprite()`, `addStairsSprite()` |
| `EnemyLabel` | private class มี constructor `EnemyLabel(String name, int hp, int maxHp, int centerPx, int topPx, double opacity)` เก็บตำแหน่งชื่อและแถบ HP ไม่มีเมธอดอื่นที่เขียนเพิ่ม |

`enemyGlyphCache` เป็น anonymous subclass ของ `LinkedHashMap` ซึ่ง override `removeEldestEntry(...)` เพื่อจำกัดภาพใน cache ไม่เกิน 16 รายการ

### 5.12 AsciiArt — คลังภาพ ASCII ของ Swing

เป็น utility class แบบ package-private มี private constructor ใช้ค่าคงที่ ไม่สร้างออบเจ็กต์ `AsciiArt` เอง ไม่มีเมธอดในคลาสหลัก

**Nested class `Sprite`:** constructor `Sprite(String[] glyphs, String[] masks)` ตรวจความสูงภาพกับ mask แล้วเติมช่องว่างให้ความกว้างตรงกัน เก็บ `glyphs`, `masks`, `width`, `height` มี private method `padRight(String s, int w)` สำหรับเติมช่องว่างท้ายแถว

**Object ของ `AsciiArt.Sprite` ที่สร้างไว้ทั้งหมด 19 ตัว:**

| กลุ่มภาพ | ชื่อออบเจ็กต์ / ค่าคงที่ |
|---|---|
| Goblin ระยะกลาง/ไกล | `GOBLIN_IDLE_A`, `GOBLIN_IDLE_B`, `GOBLIN_LUNGE`, `GOBLIN_RECOIL` |
| Goblin ระยะใกล้ | `GOBLIN_CLOSE_IDLE`, `GOBLIN_CLOSE_IDLE_B`, `GOBLIN_CLOSE_RECOIL`, `GOBLIN_CLOSE_LUNGE` |
| สิ่งของและบันได | `KEY`, `POTION`, `ARMOR`, `SWORD_PICKUP`, `STAIRS` |
| ดาบในมือ | `SWORD_IDLE`, `SWORD_WINDUP`, `SWORD_SLASH_MID`, `SWORD_SLASH_END` |
| มือเปล่า | `UNARMED_WINDUP`, `UNARMED_STRIKE` |

`AsciiArt.ARMOR` เป็นข้อมูลภาพของเกราะ ส่วน `Leather Armor` เป็นออบเจ็กต์ไอเทมชนิด `dungeon.Armor` ซึ่ง renderer เลือกภาพนี้ไปแสดง

### 5.13 ScenePalette — ชุดสีและหมอกตามระยะ

เป็น utility class แบบ package-private มี private constructor และเมธอด static ใช้ตารางสี 16 ระดับของกำแพง พื้น เพดาน และประตู

| Method | สิ่งที่ทำได้ |
|---|---|
| `depthIndex(double dist, double maxDist)` | แปลงระยะเป็น index ของตารางสี |
| `spriteColor(char mask, String variant, double dist, double hitFlash, double opacity, double shimmer)` | เลือกสี sprite จากชนิด mask วัสดุ ระยะ แสงตอนโดน และความทึบ |
| `lerpRgb(int c1, int c2, double t)` | ผสมสี RGB สองค่า |

เมธอดข้างต้นเข้าถึงได้ภายใน package เมธอด private คือ `goblinBaseColor(...)`, `keyBaseColor(...)`, `potionBaseColor(...)`, `armorBaseColor(...)`, `swordBaseColor(...)`, `unarmedBaseColor(...)`, `stairsBaseColor(...)` สำหรับสีพื้นฐานแต่ละภาพ และ `blendDepth(...)`, `quantizeRgb(...)`, `clampByte(...)` สำหรับผสมสีตามระยะ ลดระดับสี และจำกัดค่าองค์ประกอบสี

### 5.14 UiTheme — ฟอนต์ สี และเครื่องมือวาด UI

เป็น utility class มี private constructor ใช้ fields และ methods แบบ static สร้างออบเจ็กต์ `Font` และ `Color` สำหรับใช้ร่วมกัน

| Method | สิ่งที่ทำได้ |
|---|---|
| `isBundledPixelFontLoaded()`, `getPixelFontFamily()` | ตรวจผลโหลดฟอนต์และอ่านชื่อ family |
| `pixelFont(float size)`, `pixelFontBold(float size)` | สร้างฟอนต์ Pixelify Sans ขนาดที่ต้องการ หรือฟอนต์สำรองเมื่อโหลดไม่ได้ |
| `numberFont(Font textFont)` | อ่านหรือสร้างฟอนต์ตัวเลขที่แยกจากตัวอักษร |
| `textWidth(FontMetrics metrics, String text)`, `drawText(Graphics2D g, String text, int x, int baseline)` | วัดและวาดข้อความโดยใช้ฟอนต์ตัวเลขให้สอดคล้องกัน |
| `enablePixelRendering(Graphics2D g2)` | ตั้งค่า rendering ของข้อความและรูปทรง |
| `colorForFeedKind(MessageFeed.Kind kind)` | เลือกสีตามชนิดข้อความ เช่น HP แดง EXP ฟ้า |
| `withAlpha(Color c, float alpha)` | สร้างสีที่ปรับความทึบแล้ว |
| `drawBox(...)`, `drawRetroFrame(...)`, `drawFlatButton(...)` | วาดกล่อง กรอบ และปุ่ม |
| `wrapText(String text, FontMetrics fm, int maxWidth)` | แบ่งข้อความเป็นหลายบรรทัดตามความกว้าง |

เมธอดภายใน: `loadFontResource(...)` โหลดฟอนต์จาก resource, `resolveNumberFamily()` เลือกฟอนต์ตัวเลข, `isNumberPart(...)` และ `runEnd(...)` แยกช่วงตัวเลข/ตัวอักษร และ `splitLongToken(...)` แบ่งคำที่ยาวเกินหนึ่งบรรทัด

### 5.15 SoundManager — เสียงของเกม Swing

`GameController` ถือออบเจ็กต์ `SoundManager` หนึ่งตัวต่อเกมที่เปิดอยู่ ระบบเสียงอ่าน WAV จาก `resources/audio/` และผสมเสียงพื้นหลังกับเอฟเฟกต์บนเธรดเสียง

| Method | สิ่งที่ทำได้ |
|---|---|
| `start()`, `close()` | เริ่มเธรดเสียงและแจ้งให้ปิดเมื่อจบการใช้งาน |
| `startAmbience()`, `stopAmbience()` | เริ่มเสียงวนและหยุดเสียงพื้นหลังเมื่อจบรอบ |
| `play(Cue cue)` | เข้าคิวเสียงเอฟเฟกต์ตามเหตุการณ์ |
| `isMuted()`, `setMuted(boolean muted)`, `getVolume()`, `setVolume(int percent)` | อ่านและปรับการปิดเสียงกับระดับเสียงช่วง 0–100 |

`Cue` เป็น enum ที่ระบุไฟล์ของแต่ละเอฟเฟกต์ ส่วน `Voice` เก็บตำแหน่งตัวอย่างเสียงของเอฟเฟกต์ที่กำลังเล่น ตัวจัดการโหลดข้อมูลผ่าน `load()` และ `samples()` จากนั้น `runAudio()` และ `mix()` ส่งเสียงไปยัง Java Sound การเปลี่ยนสถานะที่ต้องหยุดเสียงค้างใช้ `cutPlayback()`

## 6. คลาสของระบบ Terminal

### 6.1 dungeon.Main — ทางเข้าแบบ Terminal

| Method | สิ่งที่ทำได้ |
|---|---|
| `main(String[] args)` | อ่าน options สร้างเกม รับคำสั่งทีละบรรทัด วาดภาพ และเลือกพิมพ์ JSON/เฟรมท้ายได้ |
| `openCommandReader(Path scriptPath)` — private | เปิดอ่านคำสั่ง UTF-8 จากไฟล์ script หรือ standard input |
| `printHelp()` — private | แสดงวิธีใช้งานและ options |

**Object ที่สร้าง:** `game = new Game()`, `renderer = new Renderer()`, `display = new TerminalDisplay(System.out, useAnsi)` รวมถึง reader และ thread สำหรับ cleanup เมื่อ JVM ปิด ไม่มีการสร้าง object ของ `dungeon.Main` ในทางเข้านี้

### 6.2 Renderer — ตัวสร้างเฟรม ASCII สำหรับ Terminal

ใช้ default constructor `Renderer()` มี public method `render(Game game, RenderSize size)` คืนเฟรมเป็น `String[]` โดยเลือกภาพตามโหมดและประกอบแถบสถานะ คำแนะนำ และ log

| Method ภายใน | หน้าที่ |
|---|---|
| `renderFirstPersonViewport(...)` | สร้างฉากมุมมองบุคคลที่หนึ่งจากแผนที่ |
| `drawEquippedSword(...)`, `addBillboardIfInFront(...)` | วาดดาบที่สวมและเพิ่มวัตถุที่อยู่หน้ากล้อง |
| `renderInventoryViewport(...)`, `renderMapViewport(...)` | วาดกระเป๋าและแผนที่ที่ค้นพบ |
| `renderVictoryViewport(...)`, `renderGameOverViewport(...)` | วาดหน้าชนะและแพ้ |
| `buildLeftPanel(...)`, `buildRightPanel(...)`, `buildLogPanel(...)` | สร้างข้อมูลสถานะ ปุ่ม และข้อความ |
| `formatKeyCount(int count)`, `writeText(...)` | จัดข้อความจำนวนกุญแจและเขียนข้อความลง buffer |
| `frac(double x)`, `firstNonSpace(String s)`, `lastNonSpace(String s)` | คำนวณส่วนทศนิยมและขอบภาพที่มีอักษร |
| `pad(String s, int width)`, `sanitizeAscii(String s)`, `repeat(char ch, int count)` | จัดความกว้าง กรองอักขระ และสร้างอักษรซ้ำ |

**Nested class `Billboard`:** มี constructor `Billboard(String kind, double z, double screenX)` เก็บชนิดวัตถุ ระยะ และตำแหน่งแนวนอนบนจอ ไม่มีเมธอดอื่นที่เขียนเพิ่ม สร้างใน `addBillboardIfInFront(...)`

### 6.3 RenderSize — ขนาดเฟรม (enum)

ค่าที่มี: `LARGE` = 240 × 70, `MEDIUM` = 160 × 50, `COMPACT` = 120 × 40 ตัวอักษร

| Method | สิ่งที่ทำได้ |
|---|---|
| `getLabel()`, `getCols()`, `getRows()` | อ่านชื่อและขนาดเฟรมทั้งหมด |
| `getLeftWidth()`, `getViewportWidth()`, `getRightWidth()`, `getViewportHeight()` | อ่านขนาดแถบข้างและช่องฉาก |
| `getLogRows()`, `getHorizon()`, `getInnerWidth()` | อ่านจำนวนบรรทัด log ระดับเส้นขอบฟ้า และความกว้างภายในกรอบ |
| `parse(String value)` | static method แปลง option เช่น `large`, `160x50`, `small` เป็นค่าของ enum; ค่าที่ไม่รองรับทำให้เกิด `IllegalArgumentException` |

Constructor ภายใน `RenderSize(...)` รับ label และขนาดแต่ละส่วนเพื่อกำหนดค่าของ enum ทั้ง 3 ตัว

### 6.4 TerminalDisplay — พิมพ์เฟรมลงหน้าจอ

Constructor: `TerminalDisplay(PrintStream out, boolean ansiEnabled)`

| Method | สิ่งที่ทำได้ |
|---|---|
| `init()` | เตรียมหน้าจอ ANSI ล้างจอและจัดการ cursor/การตัดบรรทัด |
| `drawFrame(String[] frame, RenderSize size)` | พิมพ์ภาพทั้งเฟรม โดยรองรับ ANSI และ plain text |
| `cleanup()` | คืน cursor และการตัดบรรทัดเมื่อออก เรียกซ้ำได้โดยไม่ทำ cleanup ซ้ำ |

### 6.5 SpriteLibrary — ภาพ ASCII ของ Terminal

เป็น utility class มี private constructor และ static method `forKind(String kind)` คืนภาพ `String[]` ตามชนิด `enemy`, `sword`, `armor`, `potion`, `key`, `stairs` หรือ `null` เมื่อไม่รู้จัก

**ข้อมูลภาพที่สร้างไว้:** arrays ชื่อ `ENEMY`, `SWORD`, `ARMOR`, `POTION`, `KEY`, `STAIRS` เป็นออบเจ็กต์ array ที่ใช้แทนภาพ ไม่ใช่คลาสลูกหรือออบเจ็กต์ไอเทมในแผนที่

## 7. Object ที่สร้างไว้จริงในเกม

### 7.1 ไอเทมทั้งหมดในด่าน

ข้อมูลมาจาก constructor ของ [DungeonMap.java](../src/dungeon/DungeonMap.java) พิกัดใช้ `(x,y)` เริ่มนับจาก 0 และเก็บใน array แบบ `[y][x]`

| ชื่อ Object (`name`) | Class | Symbol | พิกัดเริ่มต้น | ความสามารถ |
|---|---|---|---|---|
| `Iron Sword` | `Weapon` → `Item` | `W` | `(3,15)` | สวมแล้ว ATK +5 |
| `Leather Armor` | `Armor` → `Item` | `A` | `(8,13)` | สวมแล้ว DEF +2 |
| `Healing Potion` ขวดที่ 1 | `Potion` → `Item` | `!` | `(7,20)` | ฟื้นสูงสุด 10 HP |
| `Healing Potion` ขวดที่ 2 | `Potion` → `Item` | `!` | `(14,8)` | ฟื้นสูงสุด 10 HP |
| `Healing Potion` ขวดที่ 3 | `Potion` → `Item` | `!` | `(20,22)` | ฟื้นสูงสุด 10 HP |
| `Healing Potion` ขวดที่ 4 | `Potion` → `Item` | `!` | `(26,22)` | ฟื้นสูงสุด 10 HP |
| `Small Mana Potion` | `ManaPotion` → `Item` | `?` | `(2,1)` | ฟื้นสูงสุด 4 Mana |
| `Mana Potion` | `ManaPotion` → `Item` | `?` | `(32,23)` | ฟื้นสูงสุด 8 Mana |
| `Copper Key` | `KeyItem` → `Item` | `k` | `(3,2)` | เปิด `Copper Door`, `keyType = "copper"` |
| `Silver Key` | `KeyItem` → `Item` | `l` | `(17,22)` | เปิด `Silver Door`, `keyType = "silver"` |
| `Iron Key` | `KeyItem` → `Item` | `m` | `(30,22)` | เปิด `Iron Door`, `keyType = "iron"` |

รวม 11 ออบเจ็กต์ คำว่า “ขวดที่ 1–4” ใช้แยกในเอกสารเท่านั้น ชื่อจริงในโค้ดของทั้ง 4 ขวดคือ `Healing Potion` เหมือนกัน และไม่มี local variable แยกชื่อให้แต่ละชิ้นตอนสร้าง

### 7.2 ประตูทั้งหมดในด่าน

| ชื่อ Object | Class | Symbol | พิกัด | กุญแจที่ต้องใช้ |
|---|---|---|---|---|
| `Copper Door` | `Door` | `K` | `(11,7)` | `Copper Key` |
| `Silver Door` | `Door` | `L` | `(23,15)` | `Silver Key` |
| `Iron Door` | `Door` | `M` | `(28,8)` | `Iron Key` |

ทุกบานเริ่มล็อก เปิดสำเร็จแล้วใช้กุญแจ 1 ดอกและเปิดค้าง แต่ผู้เล่นยังอยู่ช่องเดิมในคำสั่งนั้น

### 7.3 ศัตรูทั้งหมดในด่าน

| ชื่อ Object | Class | พิกัด | HP | ATK | EXP เมื่อตาย |
|---|---|---|---|---|---|
| `Goblin 1` | `Enemy` | `(7,6)` | 12 | 5 | 5 |
| `Goblin 2` | `Enemy` | `(20,5)` | 12 | 5 | 5 |
| `Goblin 3` | `Enemy` | `(14,21)` | 12 | 5 | 5 |
| `Goblin 4` | `Enemy` | `(24,15)` | 12 | 5 | 5 |
| `Goblin 5` | `Enemy` | `(30,14)` | 12 | 5 | 5 |
| `Goblin 6` | `Enemy` | `(28,9)` | 12 | 5 | 5 |

### 7.4 ออบเจ็กต์ระบบในเส้นทางเปิดเกม Swing ปกติ

| ผู้สร้าง | Object / Field | Class | หน้าที่ |
|---|---|---|---|
| `SwingMain.main()` | local `window` | `GameWindow` | หน้าต่างหลัก |
| `GameWindow()` | `gamePanel` | `GamePanel` | พื้นที่วาดและ input |
| `GamePanel()` | `controller` | `GameController` | ตัวประสานเกม |
| `GamePanel(GameController)` | `sceneRenderer`, `overlayRenderer` | `SceneRenderer`, `OverlayRenderer` | วาดฉากและหน้าจอย่อย |
| `GamePanel(GameController)` | `frameTimer` | `javax.swing.Timer` | ส่ง tick ประมาณ 30 ครั้งต่อวินาที |
| `GameController()` | `game` | `Game` | สถานะและกติกาจริง |
| `GameController(Game)` | `presentation`, `animator`, `feed` | `Presentation`, `GameAnimator`, `MessageFeed` | ข้อมูลภาพ จังหวะภาพ และข้อความ |
| `Game.reset()` | `player`, `map` | `Player`, `DungeonMap` | ผู้เล่นและโลกชุดใหม่ |
| `DungeonMap()` | `floorItems`, `doors`, `enemies` | ที่เก็บออบเจ็กต์ `Item`, `Door`, `Enemy` | จัดเก็บสิ่งที่มีในด่าน |

ระหว่างเล่นยังสร้าง `ActionOutcome`, `ContextHint`, `MessageFeed.Entry`, `Presentation.EnemyVisual`, `OverlayRenderer.HitRegion`, `WorldSprite`, `EnemyLabel` และ `EnemyGlyphKey` ตามเหตุการณ์/การวาด รายการในตารางเป็นชื่อ reference ที่มีอยู่จริง ส่วน object จาก Java เช่น `Color`, `Font`, `BufferedImage`, `Rectangle`, collections และ listener ใช้สนับสนุนการทำงาน

**บันไดไม่ได้มีคลาสหรือออบเจ็กต์ `Stairs` ของกติกา:** เก็บเป็นค่าพิกัด `DungeonMap.STAIRS_X = 28`, `STAIRS_Y = 3` แล้วตรวจด้วย `isStairs()` เมื่อเดินถึงจะเป็น `VICTORY` ของด่านแรก ยังไม่ได้สร้างแผนที่ด่านสอง

## 8. ชนิดข้อมูลซ้อนภายในและ Anonymous Class

### 8.1 Named nested types ทั้งหมด 17 ตัว

| ชื่อเต็ม | ชนิด | เกี่ยวข้องกับอะไร |
|---|---|---|
| `Renderer.Billboard` | private static class | วัตถุบนจอ Terminal |
| `ActionOutcome.Type` | public enum | ประเภทผลคำสั่ง |
| `ActionOutcome.ResourceChange` | private record | กลุ่มค่าทรัพยากรก่อน/หลังที่ constructor ของผลคำสั่งใช้ |
| `Enemy.Reward` | public record | EXP/WP ที่รับพร้อมกันครั้งเดียว มี accessor `exp()`, `wp()` และ `equals()`, `hashCode()`, `toString()` ที่ Java สร้างให้ |
| `AsciiArt.Sprite` | static class, package-private | ภาพ ASCII และ color mask |
| `GameAnimator.Phase` | public enum | ช่วงแอนิเมชัน |
| `GameAnimator.BeatListener` | public interface | callback ตามจังหวะภาพ |
| `GameController.ContextHint` | public static class | คำแนะนำสิ่งที่อยู่ด้านหน้า |
| `MessageFeed.Kind` | public enum | ประเภทข้อความ |
| `MessageFeed.Entry` | public static class | ข้อความหนึ่งรายการ |
| `OverlayRenderer.HitRegion` | public static class | กรอบคลิกและ callback |
| `Presentation.EnemyVisual` | public static class | ข้อมูลศัตรูเฉพาะการแสดงภาพ |
| `SceneRenderer.EnemyGlyphKey` | private record | key ของ cache ภาพศัตรู |
| `SceneRenderer.WorldSprite` | private static class | ข้อมูลวัตถุที่ฉายลงจอ |
| `SceneRenderer.EnemyLabel` | private static class | ตำแหน่งชื่อและแถบ HP ศัตรู |
| `SoundManager.Cue` | public enum | ชนิดเสียงเอฟเฟกต์และชื่อไฟล์ WAV |
| `SoundManager.Voice` | private static class | ข้อมูลเสียงและตำแหน่งเล่นของเอฟเฟกต์หนึ่งเสียง |

Constructor และ method ของแต่ละตัวอธิบายไว้ใต้คลาสเจ้าของแล้ว nested types เหล่านี้ไม่ใช่ subclass ของคลาสเจ้าของเพียงเพราะประกาศซ้อนอยู่ภายใน

### 8.2 Anonymous Class ที่ประกาศใน src

เป็น class ที่สร้างพร้อมออบเจ็กต์โดยไม่ตั้งชื่อคลาส มีจุดประกาศ 7 จุด โดยบางจุดสร้างหลายออบเจ็กต์ เช่น action ของแต่ละ key binding

| ตำแหน่ง | สืบทอด / Implement | Method ที่ override และหน้าที่ |
|---|---|---|
| `GamePanel.bindKey()` ฝั่งกด | `AbstractAction` | `actionPerformed(ActionEvent)` ส่งปุ่มไป `onKeyPressed()` และขอวาดใหม่ |
| `GamePanel.bindKey()` ฝั่งปล่อย | `AbstractAction` | `actionPerformed(ActionEvent)` ส่งไป `onKeyReleased()` |
| `GamePanel.installListeners()` | `FocusAdapter` | `focusLost(FocusEvent)` ล้างปุ่มค้าง |
| `GamePanel.installListeners()` | `MouseAdapter` | `mouseMoved(...)`, `mouseExited(...)` จัด hover; `mousePressed(...)` จัดคลิก; `mouseWheelMoved(...)` เลื่อน Log หรือรายการไอเทม |
| constructor ของ `GameWindow` | `WindowAdapter` | `windowOpened(...)` ขอ focus; `windowClosing(...)`, `windowClosed(...)` หยุด timer/ล้างปุ่ม; `windowDeactivated(...)` ล้างปุ่ม |
| constructor ของ `GameWindow` | `WindowFocusListener` | `windowGainedFocus(...)` ขอ focus และ `windowLostFocus(...)` ล้างปุ่ม |
| field `SceneRenderer.enemyGlyphCache` | `LinkedHashMap` | `removeEldestEntry(...)` ลบรายการเก่าสุดเมื่อเกิน 16 รายการ |

Enum ทุกตัวมี `values()` และ `valueOf(String)` ที่ Java สร้างให้โดยอัตโนมัติ ไม่ใช่เมธอดที่ประกาศเพิ่มในไฟล์ และ enum constants เป็นออบเจ็กต์ของ enum ที่มีอยู่ล่วงหน้า ใช้เช่น `Direction.NORTH` โดยไม่เรียก `new`

## 9. คลาสทดสอบใน test

คลาสเหล่านี้อยู่ใน default package ใช้ตรวจระบบ ไม่ใช่ตัวละครหรือของในด่าน ไม่มี subclass ที่ประกาศในโปรเจกต์ และรันผ่าน static `main()` โดยไม่ต้องสร้างออบเจ็กต์ของคลาสทดสอบเอง

### 9.1 RuleVerifier

ไฟล์: [RuleVerifier.java](../test/RuleVerifier.java)

| Method | สิ่งที่ตรวจ |
|---|---|
| `main(String[] args)` | เรียกชุดตรวจทั้งหมดและรายงานจำนวนที่ผ่าน |
| `verifyMapAndStart()` | จำนวนสิ่งของ/ศัตรู/ประตูและสถานะเริ่มต้น |
| `verifyInvalidInputAndRotation()` | คำสั่งผิดและการหมุน |
| `verifyEquipmentPotionAndMapDiscovery()` | สวมของ ใช้ยา และค้นพบแผนที่ |
| `verifyDoorLockingAndCombatLevelUp()` | เปิดประตู การตี EXP และขึ้นเลเวล |
| `verifyGameOverAndReset()`, `verifyEofExit()` | ตาย เริ่มใหม่ และจบ input |
| `verifyAllRenderSizesAndModes()`, `verifyFrameDimensions(...)` | ขนาดเฟรมในแต่ละโหมด |
| `runCommands(Game g, String... cmds)` | ตัวช่วยส่งหลายคำสั่ง |
| `assertEquals(...)`, `assertTrue(...)`, `assertFalse(...)` | ตัวช่วยยืนยันผล |

ทุกเมธอดนอกจาก `main()` เป็น private static

### 9.2 SwingVerification

ไฟล์: [SwingVerification.java](../test/SwingVerification.java)

| Method | สิ่งที่ตรวจ / หน้าที่ |
|---|---|
| `main(String[] args)` | รันชุดตรวจแบบ headless บน Swing EDT |
| `verifyNoEnterKeyBindingsAndSuppression()` | ปุ่มไม่ต้อง Enter การกันปุ่มซ้ำ และการล็อกระหว่างแอนิเมชัน |
| `verifyGameToAnimationBridgeAndCombatBeats()` | การส่งผล core ไปยังภาพและจังหวะต่อสู้ |
| `verifyDelayedGameOverPresentation()` | หน้าจอแพ้ต้องรอภาพการโจมตีจบ |
| `verifyOverlaysInventoryAndJournalPersistence()` | หน้าจอย่อย กระเป๋า และประวัติข้อความ |
| `verifyInventoryEquipmentTogglesAndCategories()` | สวม/ถอดด้วยปุ่มเดิม ตรวจ ATK/DEF การจัดหมวด เลขช่อง และการเลื่อนถึงของครบทุกชิ้น |
| `inventoryHitRegions(...)`, `clickInventoryActionButton(...)` | ตัวช่วยตรวจพื้นที่คลิกและจำลองกดปุ่มใช้ไอเทม |
| `verifyCleanReset()`, `assertCleanStartState(...)` | เริ่มใหม่แล้วสถานะถูกล้าง |
| `verifyOffscreenRenderingAtTargetResolutions()` | วาดหน้าจอหลายขนาดโดยไม่เปิดหน้าต่าง |
| `verifyWinRouteThroughSwingController()` | เล่นเส้นทางจบด่านผ่าน controller |
| `verifyStationaryResizePreservesSceneDetails()`, `countSceneDetailPixels(...)` | ตรวจรายละเอียดภาพหลังเปลี่ยนขนาด |
| `verifyBundledPixelFontAndLicenseFromClasspath()` | ฟอนต์และ license ใน resource |
| `findBoundAction(...)`, `fireKeyPress(...)`, `fireKeyRelease(...)`, `tapKey(...)`, `tapKeys(...)` | ตัวช่วยจำลองปุ่มจริงของ Swing |
| `advanceUntilPhase(...)` | เดินเวลาจนถึง phase ที่ต้องการ |
| `renderPanel(...)`, `countDistinctColors(...)`, `imagesDiffer(...)` | ตัวช่วยสร้างและเปรียบเทียบภาพ |
| `assertTrue(...)`, `assertEquals(...)` | ตัวช่วยยืนยันผล |

ทุกเมธอดนอกจาก `main()` เป็น private static

### 9.3 MonsterVisualVerifier

ไฟล์: [MonsterVisualVerifier.java](../test/MonsterVisualVerifier.java)

| Method | สิ่งที่ตรวจ / หน้าที่ |
|---|---|
| `main(String[] args)` | วาดภาพเดินเข้าหา Goblin 202 เฟรม ตรวจว่าขนาดไม่หดฉับพลัน และบันทึกภาพตัวอย่าง |
| `body(BufferedImage im, BufferedImage background)` | หา bounding rectangle ของตัวศัตรูด้วยความต่างจากภาพพื้นหลัง |
| `frame(SceneRenderer renderer, Game game, Presentation p, int w, int h)` | วาดฉากลง `BufferedImage` |

`body()` และ `frame()` เป็น package-private static

### 9.4 ManaSkillVerification

ไฟล์: [ManaSkillVerification.java](../test/ManaSkillVerification.java) รันผ่าน static `main(String[] args)` บน Swing EDT แบบ headless ระบุโฟลเดอร์ใน argument แรกเพื่อบันทึกภาพตัวอย่างจาก renderer จริงได้

| Method | สิ่งที่ตรวจ / หน้าที่ |
|---|---|
| `verifyManaBoundsAndLevelRewards()` | Mana เริ่มต้น ขอบเขต การใช้/ฟื้น และรางวัลหลาย Level up |
| `verifySkillLearningGuards()` | เงื่อนไข Level/WP เรียนซ้ำ และค่าของ Surge |
| `verifyNextAttackAndNormalRegeneration()` | บัฟโจมตีครั้งเดียว การคงบัฟเมื่อเดิน/เมนู/ชน และการฟื้นจากโจมตีปกติ |
| `verifyKillAndLevelUpAwards()` | WP จากการฆ่าและ Level up ใน action เดียว และการรับ EXP/WP ซ้ำไม่ได้ |
| `verifyEquipmentChangesAndDeath()` | อุปกรณ์ปัจจุบันยังเป็นฐาน ATK และความตายล้างบัฟ |
| `verifyManaPotionsAndSnapshots()` | ยาต่างขวด ฟื้นเต็ม/ไม่เต็ม และค่าก่อน/หลังในผลคำสั่ง |
| `verifySkillOverlayKeyboardMouseAndReset()` | E, การคลิกจริง, `[NEW]`, Unlock/Use/In Use, Mana ไม่พอ และ reset |
| `verifyStagedHudAndBusySkillInput()`, `advanceTo(...)` | ค่าบน HUD เปลี่ยนตรงจังหวะภาพ และ E ถูกระงับขณะแอนิเมชัน |
| `learnedSurgeGame()`, `hits(...)`, `actionButton(...)`, `clickAction(...)`, `click(...)`, `tap(...)` | เตรียมสถานะและจำลอง key binding/เมาส์ที่ใช้จริง |
| `render(...)`, `preview(...)`, `equals(...)`, `check(...)` | วาด/บันทึกภาพและยืนยันผล |

ทุกเมธอดนอกจาก `main()` เป็น private static

## 10. ตัวอย่างการทำงานร่วมกันของ Class และ Method

### เก็บและสวม Leather Armor

1. `DungeonMap()` สร้าง `new Armor("Leather Armor", 'A', 2)` ไว้ที่ `(8,13)`
2. ผู้เล่นกด W → `GameController.executeCoreAction("W")` → `ActionOutcome.execute()` → `Game.handleCommand()` → `resolveForward()`
3. เมื่อเดินถึงช่องเกราะ `map.takeFloorItemAt()` นำเกราะออกจากพื้น และ `player.addItem()` เพิ่มเกราะชิ้นเดิมเข้ากระเป๋า
4. เปิด inventory และเลือกใช้ → `Game.handleInventoryCommand()` เรียก `chosen.useFromInventory(player)` โดย `chosen` มีชนิดอ้างอิงเป็น `Item`
5. Java เลือกเมธอดของออบเจ็กต์จริงคือ `Armor.useFromInventory()` แล้วเรียก `player.equipArmor(this)`
6. `player.getDefense()` จึงได้ 2 และ UI อ่านสถานะใหม่ไปแสดง หากกดปุ่มเดิมอีกครั้งจะเรียก `player.equipArmor(null)` ถอดเกราะและคืน DEF เป็น 0 โดยเกราะยังอยู่ในกระเป๋า

ขั้นตอนนี้แสดง inheritance และ polymorphism: ระบบกระเป๋าเรียกเมธอดเดียวกันผ่าน `Item` แต่ผลเป็นการสวมอาวุธ สวมเกราะ ฟื้นเลือด หรือแสดงข้อมูลกุญแจตาม subclass ของออบเจ็กต์

### โจมตีศัตรู

1. กด W เมื่อ `Enemy` อยู่ช่องติดกันด้านหน้า → `Game.resolveCombat(enemy)`
2. `enemy.takeDamage(player.getAttack())` ลด HP ศัตรู
3. ถ้าตาย `enemy.claimExpReward()` ให้รางวัลครั้งเดียว แล้ว `player.gainExp()` จัดการเลเวล; ถ้ายังมีชีวิตจะสวนกลับและเรียก `player.takeDamage()`
4. `ActionOutcome` เก็บค่าก่อน/หลัง → `GameAnimator` แสดงภาพตาม `Phase` → `GameController` รับ callback เพื่อแสดงข้อความตามจังหวะ

### เปิดประตู

1. กด W ขณะหันหาประตูล็อก → `Game.resolveForward()` ใช้ `door.getRequiredKeyType()` ค้นผ่าน `player.findKey()`
2. ถ้ามีกุญแจ `player.consumeKey()` นำออก 1 ดอก แล้ว `door.unlock()` เปลี่ยนสถานะประตู
3. ผู้เล่นยังอยู่พิกัดเดิม และกด W ครั้งถัดไปจึงเดินผ่าน

## 11. คลาส Mana และ Skill

### 11.1 ManaPotion — ยาฟื้น Mana

สืบทอด `Item` โดยตรง Constructor `ManaPotion(String name, char symbol, int manaAmount)` กำหนดค่าฟื้นแต่ละขวดและใช้ `kind = "mana_potion"` มี `getManaAmount()` อ่านปริมาณ, `getSummary()` สรุปการฟื้น และ `useFromInventory(Player)` เรียก `restoreMana()` แล้วนำขวดออกเฉพาะเมื่อฟื้นได้จริง Mana เต็มจะไม่เสียขวด

**Object ในด่าน:** `Small Mana Potion` ฟื้น 4 ที่ `(2,1)` และ `Mana Potion` ฟื้น 8 ที่ `(32,23)` ทั้งสองถูกจัดอยู่หมวด Potion บน UI

### 11.2 Skill — คลาสแม่ของสกิล

เป็น abstract class มี protected constructor `Skill(String id, String name, int requiredLevel, int wpCost, int manaCost, String description)` เก็บคำจำกัดความสกิลที่แก้ไขไม่ได้ ส่วนการเรียน/อ่าน Detail เก็บแยกใน `Player`

| Method | หน้าที่ |
|---|---|
| `getId()`, `getName()` | อ่าน ID และชื่อสกิล |
| `getRequiredLevel()`, `getWpCost()`, `getManaCost()` | อ่าน Level ที่ต้องถึง ค่าเรียน WP และค่าใช้ Mana |
| `getDescription()` | อ่านคำอธิบาย |
| `getAttackBonus()` | abstract method อ่านโบนัสโจมตีของชนิดสกิล |
| `createEffect()` | abstract method สร้าง `PendingSkillEffect` ใหม่ให้ผู้เล่นเมื่อใช้สำเร็จ |

**Subclass โดยตรง:** `AttackBoostSkill` ไม่มีการสร้าง `new Skill(...)` โดยตรง

### 11.3 AttackBoostSkill — สกิลเพิ่มการโจมตีครั้งถัดไป

Constructor `AttackBoostSkill(String id, String name, int requiredLevel, int wpCost, int manaCost, String description, int attackBonus)` เพิ่มค่าบวก ATK จากข้อมูลฐานของ `Skill` โดย override `getAttackBonus()` และ `createEffect()`

**Object ที่สร้างไว้:** `SkillCatalog.SURGE` เป็น `new AttackBoostSkill(...)` ชื่อ `Surge`, ID `surge`, ต้องถึง Level 2, ใช้ 3 WP เพื่อเรียนครั้งเดียว และ 5 Mana เพื่อเตรียม ATK +5 หนึ่งการโจมตี

คำอธิบาย: `Adrenaline surged through the entire body, +5 ATK for the next attack.`

### 11.4 PendingSkillEffect — เอฟเฟกต์ที่เตรียมไว้

Constructor `PendingSkillEffect(Skill skill, int attackBonus)` เก็บต้นทางสกิลและโบนัสที่รอใช้ มี `getSkill()` และ `getAttackBonus()` อ่านข้อมูล ไม่มีการเดินเวลาหรือหัก Mana ในคลาสนี้ `Player` นำ object ออกเมื่อ `Game.resolveCombat()` ใช้โบนัสกับศัตรูจริง หรือเมื่อผู้เล่นตาย

### 11.5 SkillCatalog — รายการสกิลกลาง

เป็น utility class มี private constructor และ object ค่าคงที่ `SURGE` มี static `getAll()` คืนรายการสกิลทั้งหมดแบบอ่านอย่างเดียว และ `findById(String id)` ค้นแบบไม่สนตัวพิมพ์เล็ก/ใหญ่ `Player.getAvailableSkills()` กรองรายการนี้ตาม Level จึงไม่แสดงสกิลที่ยังไม่ถึงเงื่อนไข
