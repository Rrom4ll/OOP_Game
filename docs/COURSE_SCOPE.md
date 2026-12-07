# ขอบเขตวิชาและตัวอย่าง OOP จากโค้ดจริง

โปรเจกต์ใช้ Java มาตรฐานสำหรับกติกาเกมใน `dungeon.game` และแพ็กเกจระบบที่เกี่ยวข้อง และ Java Swing / Java2D สำหรับหน้าต่าง, ปุ่ม, ภาพ First-Person ASCII และแอนิเมชัน (`package dungeon.swing`) ไม่มี game engine หรือ dependency ภายนอก Build target **Java 21**

เอกสารนี้ชี้หลักฐานในโค้ดจริงสำหรับอธิบายแนวคิด OOP ไม่ใช่การรับรอง rubric ของรายวิชา ทีมยังต้องตรวจเทียบโจทย์อาจารย์เองตาม [CHECKLIST](CHECKLIST.md)

## 1. หลัก OOP ที่มีหลักฐานในโค้ดจริง

| หลักการ OOP | ตัวอย่างจริงใน Source Code |
|---|---|
| Class & Object | `Game` สร้าง `Player`, `DungeonMap`, `Enemy`, `Door`, `Chest`, `RewardOffer` และออบเจ็กต์ไอเทมแยกแต่ละชิ้นในรอบ |
| Encapsulation | ฟิลด์สถานะ (`hp`, `mana`, `worldTurn`, `secretType`, `cards`, `revealed[]`) เป็น `private`; `Chest.getRevealedType()` และ `RewardOffer.getRevealedCard(i)` ซ่อนข้อมูลจนกว่าจะเปิดจริง; `getInventory()` คืน list อ่านอย่างเดียว |
| Inheritance | `Weapon`, `Armor`, `Potion`, `ManaPotion`, `KeyItem` extends abstract `Item`; `AttackBoostSkill` / `TacticalSkill` extends abstract `Skill`; `GameWindow extends JFrame`; `GamePanel extends JPanel` |
| Abstraction & Interface | `Item` กำหนด abstract `getSummary()` / `useFromInventory(Player)`; `Skill` กำหนด `createEffect(int)` / `formatDescriptionForPowerHalves(int)`; abstract class `RewardCard` กำหนด preview/apply ของการ์ด; interfaces `EnemyBehavior`, `RewardDefinition`, `DungeonMapFactory`, `GameAnimator.BeatListener` |
| Polymorphism & Strategy Pattern | `Enemy` มอบหมายการตัดสินใจในเทิร์นให้ `EnemyBehavior` (`PursuerBehavior`, `GuardBehavior`, `RoleBehavior`); `RewardOffer` เรียก `RewardCard.preview(Player)` / `apply(Player)` โดยไม่แยก if-else ตามชนิด (`StatusRewardCard`, `EquipmentRewardCard`, `SkillRewardCard`); `Game` สร้างโลกผ่าน `DungeonMapFactory` (`ProceduralDungeonGenerator` vs `FixedFloor1MapFactory`) |
| Composition | `Game` ประกอบด้วย `Player`, `DungeonMap`, `RewardGenerator`, `EnemyTurnScheduler`; `Player` มี `inventory` และ `Map<String, SkillProgress>`; `GameController` ประกอบด้วย `Game`, `GameAnimator`, `Presentation`, `MessageFeed` |
| Factory vs Mutable State | `ItemDefinition.createItem(RewardRarity)` สร้างอินสแตนซ์ `Weapon`/`Armor` ใหม่ทุกครั้ง; `Skill` เป็นนิยามไม่เปลี่ยนค่า แยกจาก `SkillProgress` ต่อผู้เล่น; `DungeonMap.copyFresh()` สร้างสำเนาโลกใหม่ที่สะอาดทุกครั้งเมื่อ Restart |
| Separation of Concerns | `dungeon.game`, `dungeon.world` และ `dungeon.enemy` คำนวณกติกา/สุ่ม/AI แบบไร้ Swing dependency (ทดสอบ headless และรัน Terminal fallback ได้); `dungeon.swing` จัดการอินพุต, แอนิเมชัน และการวาดโดยไม่แก้สูตร HP/EXP/รางวัล |

## 2. ลำดับการทำงานที่ใช้อธิบายหน้าห้องได้ตรงโค้ด

1. **การใช้ไอเทมจากกระเป๋า (`Polymorphism`):** ผู้เล่นเลือกช่อง → `Game.handleInventoryCommand` → `Item.useFromInventory(player)` → subclass ทำงานตามชนิด (Equip/Unequip, ฟื้น HP/Mana, แสดงคำแนะนำกุญแจ) → หากมีผลจริง จึง `commitPaidWorldTurn`
2. **การต่อสู้และเทิร์นโลก (`Strategy + Single Turn`):** `W` หน้าศัตรู → `Game.resolveCombat` → (ถ้าเป็น Elite สงบอยู่ จะ `engage()`) → `Enemy.takeDamage` → หากตาย `claimReward()` ครั้งเดียวและ `grantExp()` → `worldTurn++` → `EnemyTurnScheduler.runEnemyPhase` เรียก `EnemyBehavior.takeTurn` ของศัตรูแต่ละตัว (เดินช้าสุด 1 ช่อง/2 เทิร์น หรือ ง้าง `WINDUP` หรือ โจมตี 1 ครั้ง) → จบ enemy phase จึงเปิด `REWARD` หรือ `GAME_OVER`
3. **หีบและรางวัล (`Shared Reward Core`):** เปิดหีบ (หรือยืนยันหีบต้องสาปใน `RISK_CONFIRM` หลัง preflight ผ่าน) → `Chest.open` เรียก `RewardGenerator.generateOffer` → `RewardOffer` เก็บการ์ดที่สุ่มครั้งเดียว → เปิดทีละใบ → เลือก 1 → ยืนยัน `RewardCard.apply(player)` → ปิดหีบเป็น `CLAIMED` → รัน enemy phase ของเทิร์นเปิดหีบครั้งเดียว
4. **การสุ่มแผนที่และการตรวจสอบ (`Factory + Validator`):** `ProceduralDungeonGenerator` ใช้สาย RNG แยก (`topology`, `placement`, `chest-type`, `risk`) สร้างแผนที่ขนาด `25×19` / `35×25` / `45×31` แล้วตรวจผ่าน `DungeonValidator` (เส้นทาง 4 ขั้น, ไม่มี bypass, จุดเกิดปลอดภัย, ยามอยู่หน้าประตูจริง, ห้องเสี่ยงข้ามได้) พร้อม retry จำกัดและ fallback

## 3. เทคโนโลยีและขอบเขตที่ส่งมอบ

- Java 21 มาตรฐาน (`java.base`, `java.desktop`, `java.prefs`), Swing `JFrame`/`JPanel`, key bindings, `javax.swing.Timer`, Java2D `Graphics2D`/`BufferedImage`, records, enums และ Collections
- PowerShell (`Build.ps1`, `scripts/launch/`) ใช้สำหรับ build, `jlink` runtime, รันชุดตรวจ 21 suites และเปิดเกมเท่านั้น ไม่ใช่กติกาเกม
- ฟอนต์ `Pixelify Sans` เป็น asset ภายใต้ SIL OFL พร้อมไฟล์ใบอนุญาต `OFL.txt`
- **ขอบเขตปัจจุบัน:** Endless หลายชั้นสุ่มผัง/ขนาด, การ์ด/หีบ/ช่องสกิล/อุปกรณ์หลายแบบ, AI หลายบทบาท ห้องเสี่ยง พ่อค้าเร่ และโต๊ะฟิวชั่น; Relic, save/load และ multiplayer ยังพักไว้

แผน/Mermaid: [PROJECT_PLAN](PROJECT_PLAN.md) · กติกา: [GAME_DESIGN](GAME_DESIGN.md) · คู่มือขยายเนื้อหา: [ADDING_CONTENT](ADDING_CONTENT.md)
