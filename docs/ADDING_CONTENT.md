# เพิ่มเนื้อหาโดยรักษากติกาเดิม

อัปเดต 6 ธันวาคม 2026 ดู [กติกา/ค่าปัจจุบัน](GAME_DESIGN.md) และ [สถาปัตยกรรม](PROJECT_PLAN.md)

ไฟล์เพิ่มเนื้อหาอยู่ใน `src/dungeon/item/` (อุปกรณ์และของใช้), `skill/` (สกิล), `reward/` (การ์ด), `enemy/` (มอน), `world/` (ชั้นและบอส), `trade/` (พ่อค้าและฟิวชั่น) และ `review/` (ฉากทดสอบ)

## อุปกรณ์

เพิ่ม `ItemDefinition` ใน `EquipmentCatalog.ALL` เลือก WEAPON/ARMOR, base power, WeaponTrait และ Mana modifier ตัวอย่าง:

```java
new ItemDefinition("equip_example", "Example Spear", EquipmentSlot.WEAPON,
    4, WeaponTrait.SPEAR, 0, "Reach two cells through clear floor.");
```

RewardCatalog สร้าง EquipmentRewardDefinition ให้อัตโนมัติ ตัวสุ่มพื้นใช้ catalog ตาม slot และหีบใช้ catalog เดียวกัน ไม่มีบังคับ rarity เพื่อให้สามใบต่างกัน อย่าแอบเพิ่ม rarity ให้ของชั้นลึก: ใช้ iLv ผ่าน `createItem(rarity,itemLevel)` และให้ preview ตรงกับ instance ที่รับ

ถ้าเป็น trait ใหม่จริง เพิ่ม enum และผลใน Game/Player พร้อม meaningful test เช่น spear โดนบังด้วยหีบ/กำแพง ห้ามเขียนสูตร combat ใน renderer

## สกิล

ใช้ `AttackBoostSkill` สำหรับบัฟโจมตีครั้งถัดไป หรือ `TacticalSkill` สำหรับ effect ปัจจุบัน:

```java
new TacticalSkill("example_bolt", "Example Bolt", 3, 4, 5,
    7, 4, 3, TacticalSkill.Effect.FIRE_BOLT, SkillPoolType.CHEST_EXCLUSIVE,
    "Hits the first visible enemy ahead.");
```

ใส่รายการใน REGULAR หรือ CHEST_EXCLUSIVE ของ SkillCatalog; หีบรวมสอง pool ให้อัตโนมัติ สาย REGULAR ต้องถูกสุ่มเสนอเมื่อเลเวลขึ้นก่อนจ่าย WP ส่วนหีบไม่จ่าย WP และไม่ติด min level

- power ใน definition เป็น base ของสกิล ไม่ใช่ค่าที่ Player ทุกคนแชร์กัน
- สกิลซ้ำใช้ SkillProgress เพิ่มครึ่ง incoming card base แบบไม่ทบต้น ห้ามปัดเศษที่เก็บ
- เรียนแล้วกับใส่ช่องเป็นคนละเรื่อง เปิดช่องด้วย card +1 สูงสุด 4 ไม่เพิ่มช่องอัตโนมัติ
- effect ใหม่เพิ่ม core handler, targeting/preflight, Mana/cooldown/paid turn และ typed animation outcome; ห้ามเสียเทิร์นหากใช้ไม่ได้
- ทดสอบ range/LOS, kill queue, exact duplicate, dead target, ไม่มี enemy phase สองรอบ และ UI preview ไม่เปลี่ยนค่าจริง

## มอน

เพิ่ม EnemyArchetype ใน EnemyCatalog: ID, name, minimumFloor, base HP/ATK/EXP, EnemyBehavior ใช้ RoleBehavior เดิมได้ หรือเขียน behavior ใหม่ตาม EnemyTurnContext

กำหนด HP/ATK เป็นค่าฐาน อย่าคูณ depth ซ้ำ: DungeonMap.forRunFloor ใช้ FloorPlan scale ครั้งเดียว รักษา leash จาก home, stationary guard, windup, no move+strike, reward once และ dormant optional Elite

ภาพเพิ่มใน RoleAsciiArt/ScenePalette และเชื่อม silhouette ให้ชื่อบทบาทสอดคล้องกัน ภาพไม่อ่าน log เพื่อคำนวณ combat

## การ์ดสถานะ/ช่องสกิล

เพิ่ม RewardDefinition ใน RewardCatalog.STATUS_POOL แยก eligibility, supportsRarity และ selectionWeight การ์ดช่องสกิลมีเฉพาะ Rare: rarity ยังสุ่มครั้งเดียวตามตาราง เมื่อสุ่ม Rare แล้วจึงเลือกเนื้อหาที่เข้ากัน ไม่ reroll จนกว่าจะได้ slot card

apply อยู่ใน `dungeon.reward` และทำงานผ่าน RewardOffer.claimSelected ครั้งเดียว UI อ่าน preview เท่านั้น ถ้าการ์ดเพิ่ม source modifier ต้องคำนวณจาก source ที่ใส่จริง ให้ถอดแล้วค่ากลับฐาน ไม่บวกค่าสะสมทุกครั้งที่กด Equip

## ชั้นและ RNG

FloorPlan เป็นเจ้าของน้ำหนัก lock prefix/ความยาก; RunFloorFactory แยก seed ของแต่ละชั้น แล้ว FloorValidator ตรวจหลังลดประตู อย่าบังคับ F1 ผ่าน validator แบบสามประตูของ geometry generator

หีบดองได้: ใช้ current Player level ที่เปิด offer เท่านั้น ไม่ snapshot level ตอนสร้าง world Seed หีบขึ้นกับ run/floor/chest ID ไม่ขึ้นกับเวลาเปิด ลำดับเปิด หรือเฟรม animation เก็บ offer หลังเปิดครั้งเดียว

ถ้าปรับ curve ใช้ LevelRarityPolicy; fixed weights มีไว้ deliberate scripted scenarios ระบุให้ชัดใน test

## ตรวจงาน

```powershell
.\Build.ps1 -VerifyAll
```

เพิ่มเนื้อหาแล้วปรับ assertions จำนวน catalog ที่ตั้งใจเปลี่ยน รักษา focused fixtures เดิม และเพิ่ม production coverage ของเนื้อหาใหม่ ไม่ลบ suite/ข้าม test เพื่อให้ผ่าน ดู [Checklist](CHECKLIST.md) แยก automatic verification ออกจาก user playtest
## ภาพไอเทมและการสุ่มขนาดตามชั้น

- ItemDefinition.id เป็น artId ด้วย; สร้างไฟล์ resources/art/items/<id>.txt เป็น ASCII 32–126 และเพิ่ม ID ใน ItemArtCatalog.load(). Legacy Weapon/Armor constructors เลือก ID จาก trait/Mana modifier ไม่จากชื่อ
- เพิ่ม consumable ใหม่ให้ระบุ artId ใน super(...), ใส่ palette ใน ScenePalette กรณีมีวัสดุ/สีใหม่ และเพิ่มใน ItemArtSeedSizeVerification เพื่อป้องกันชื่อกับภาพไม่ตรงกัน Missing art ต้องถูกตรวจพบ ไม่ใช้ดาบเป็น fallback
- ใช้ช่องว่างนอก silhouette เป็นโปร่งใส ภายในเป็นพื้นมืด; # โลหะ, =/+ ทอง, % ด้ามไม้/หนัง, : น้ำยา, */@ ไฮไลต์ ศิลปะเป็นต้นฉบับใน repo ไม่ต้องดาวน์โหลดภาพ
- RunFloorFactory เลือก CompactFloorGenerator ที่ F1–2 และ preset ของ ProceduralDungeonGenerator ที่ F3–4/F6–8/F9+ ทุก 5 ชั้นใช้ห้องบอส ส่วน forced preset ใช้กับชั้นทั่วไป
- SeedCode รับผิดชอบแปลง/อ่านรหัส; อย่าใช้ hash ตัดรหัสเพื่อแสดง เพราะจะกลับมาเล่นซ้ำไม่ได้ ใช้ Game.getSeedCode() ใน UI; getSeed() ใช้ภายในและ state dump เท่านั้น

## กระเป๋าและสถานะสกิล

InventoryPolicy จัดประเภทและนับช่องตามชิ้นจริง รวมอุปกรณ์ที่สวม กุญแจนับเพื่อแสดงผลโดยไม่มีเพดานความจุ Player ถือความจุของรอบและเพิ่มผ่าน CapacityRewardDefinition (Status) ของใช้ใหม่กำหนด artId เพื่อให้ UI เรียกภาพได้

เส้นทางรับไอเทมต้องใช้ canAddItem/addItem ที่คืนผล และตรวจผลก่อนลบ source; หีบใช้ RewardOffer เพื่อรับ/แทนเพียงครั้งเดียว InventoryDecision เก็บ identity ของ source และรอ explicit confirmation ขยายระบบผ่าน class นี้ อย่าลบของก่อนถามหรือเขียนของลง Player ตรงจาก Swing

SkillStatusView อ่านจาก Game.getSkillTargets และสถานะ Player ไม่จำลองเทิร์น ไม่ยิง CAST เพื่อทดสอบว่าใช้ได้หรือไม่ HUD กับหน้า E ใช้ helper เดียวกัน การเพิ่มสกิลที่มี effect active แบบใหม่ต้องอัปเดตการอ่านสถานะนั้นด้วย

หีบที่เปิดแต่ยังไม่รับเก็บ offer ใน Chest; ห้ามสร้างใหม่ใน reopen ดึงชุดเดิมพร้อม reveal/selection ออกมา หีบที่ claimed ลบจาก DungeonMap และ reset สร้างจาก pristine factory เท่านั้น

## ห้องบอส

`RunFloorFactory` ใช้ Seed เลือกบอสชั้น 5 และสลับบอสทุก 5 ชั้น `WardenArena` ดูแลเสาและแนวพุ่ง `DragonArena` ดูแลช่องเตือน พ่นไฟ และลาวา บอสทำงานผ่าน `EnemyTurnScheduler` และส่งเหตุการณ์ให้ Swing แสดงผล ตรวจการเปลี่ยนกติกาด้วย `WardenVerification` และ `DragonVerification`
