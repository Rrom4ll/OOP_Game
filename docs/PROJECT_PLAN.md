# โครงสร้างและแผนพัฒนาปัจจุบัน

อัปเดต 5 ธันวาคม 2026 — Swing v2 ด่านแรก พร้อม Mana, Wishdom Point และ Surge

## โครงสร้างที่ใช้จริง

```text
src/Main.java                       ทางเข้าสำหรับ IDE → SwingMain
src/dungeon/                        กติกาเกม + Terminal frontend เดิม
src/dungeon/swing/                  Swing frontend และแอนิเมชัน
resources/fonts/                    ฟอนต์ Pixelify Sans + OFL
test/                               ชุดตรวจ + data/win-route.txt
launcher/                           ต้นฉบับตัวเปิด Windows
Build.ps1                           compile/test/สร้าง portable release
build/ และ release/                 ไฟล์สร้างใหม่ ไม่อยู่ใน Git
```

| ส่วน | คลาสและหน้าที่ |
|---|---|
| ประสานกติกา | `Game`: แปลคำสั่ง ตรวจเดิน ตี ประตู เก็บของ ชนะ/แพ้/reset |
| โลก | `DungeonMap`, `Direction`, `Door`: map คงที่ discovery สิ่งขวางและทิศ |
| ตัวละคร/ของ | `Player`, `Enemy`, abstract `Item`, `Weapon`, `Armor`, `Potion`, `ManaPotion`, `KeyItem` |
| Skill | abstract `Skill`, `AttackBoostSkill`, `SkillCatalog`, `PendingSkillEffect`; catalog มี Surge Level 2 / 3 WP / 5 Mana / ATK +5 ครั้งถัดไป |
| ตัวควบคุม GUI | `GameController`: ปุ่มและ overlay; `ActionOutcome`: snapshot ก่อน/หลัง action เดียว |
| ภาพเคลื่อนไหว | `GameAnimator`, `Presentation`: กล้องและจังหวะภาพ ไม่ใช่สูตรต่อสู้อีกชุด |
| หน้าจอ | `SwingMain`, `GameWindow`, `GamePanel`, `OverlayRenderer`, `UiTheme`, `MessageFeed` |
| ฉาก ASCII | `SceneRenderer`, `AsciiArt`, `ScenePalette`: ฉาก/มอน/ดาบและการบังกัน; WallTorch รุ่นแก้อยู่ใน branch เฟส 0 รอทดสอบ |
| Terminal เดิม | `dungeon.Main`, `Renderer`, `TerminalDisplay`, `RenderSize`, `SpriteLibrary` |

## API ที่ทีมต้องยึดตาม

ใช้ package `dungeon` และ `dungeon.swing` ทิศใช้ enum ไม่ใช่ int; `Enemy`/`Door` เก็บพิกัดของตนเอง

| จุดเชื่อม | API จริง |
|---|---|
| Game | `Game()`, `boolean handleCommand(String)`, `reset()`, `getPlayer()`, `getMap()`, `getMode()` |
| สร้างผู้เล่น | `Player(int startX, int startY, Direction startDirection)` |
| พิกัด/ทิศ | `setPosition(int,int)`, `turnLeft()`, `turnRight()`, `Direction getDirection()` |
| กระเป๋า | `List<Item> getInventory()` อ่านอย่างเดียว; `void addItem(Item)`, `boolean removeItem(Item)` |
| อุปกรณ์ | `void equipWeapon(Weapon)`, `void equipArmor(Armor)`, getters ของของที่สวม |
| เลือด/EXP | `int takeDamage(int)`, `int heal(int)`, `int gainExp(int)`, `getExpThreshold()` |
| Mana/WP | `getMana()`, `getMaxMana()`, `restoreMana(int)`, `spendMana(int)`, `getWishdomPoints()`, `addWishdomPoints(int)` |
| Skill ผู้เล่น | `getAvailableSkills()`, `getLearnedSkills()`, `learnSkill(Skill)`, `activateSkill(Skill)`, `hasViewedSkill(Skill)`, `markSkillViewed(Skill)` |
| บัฟโจมตี | `getPendingAttackBonus()`, `getAttackDisplay()`, `consumePendingAttackBonus()`; consume เฉพาะหลัง core ยืนยันว่าตีศัตรูมีชีวิต |
| มอน | `Enemy(int x,int y,String name,int maxHp,int attack,int expReward[,int wpReward])`, `takeDamage(int)`, `claimReward()` คืน `Enemy.Reward` ครั้งเดียว; `claimExpReward()` ยังรองรับผู้เรียกเดิม |
| ฐานไอเทม | `Item(String name,char symbol,String kind)`; `getSummary()` และ `useFromInventory(Player)` เป็น abstract |
| ไอเทม | `Weapon/Armor/Potion(String name,char symbol,int bonusOrHeal)` |
| กุญแจ | `KeyItem(String name,char symbol,String keyType,String doorName)` |
| ประตู | `Door(int x,int y,String name,char symbol,String requiredKeyType)`, `matchesKey(KeyItem)`, `unlock()`, `isOpen()` |
| อ่านโลก | `getLivingEnemyAt(x,y)`, `getFloorItemAt(x,y)`, `takeFloorItemAt(x,y)`, `getDoorAt(x,y)`, `isSolidForRay(x,y)` |
| วาด GUI | `SceneRenderer.paint(Graphics2D, Rectangle, Game, Presentation)` |

ไม่มี `Player.attack()`, `Enemy.attack()`, `getItems()`, `getDescription()` หรือ `Dungeon.goDown()` ตามแผนเก่า การประสานการต่อสู้อยู่ใน `Game.resolveCombat()` ส่วน Item แต่ละชนิดทำ Equip/Use ผ่าน polymorphism

Guard เช่นเลือกของจาก inventory ตรวจช่องเดิน และตรวจประตู อยู่ใน Game/Item/UI ตามหน้าที่ อย่าอ้างว่า public setter ทุกตัวตรวจพิกัดหรือเช็ก ownership ให้แล้ว; หากจะเปิด API ให้โมดูลอื่นใช้ ต้องเพิ่มเงื่อนไขและ tests ก่อน

## ลำดับหนึ่ง action

1. ปุ่ม → GameController → ActionOutcome เรียก Game.handleCommand หนึ่งครั้ง
2. Game แก้ข้อมูลจริงตามกติกา แล้วได้ผลก่อน/หลัง action
3. GameAnimator ใช้ผลนั้นแสดงง้าง/โดน/สวน/ตาย กล้องและตัวเลขเปลี่ยนตามจังหวะ
4. Renderer อ่านโลกและ Presentation ไม่หักเลือดหรือแจก EXP
5. จบแอนิเมชันจึงรับ gameplay action ถัดไป; Game Over/VICTORY รอจังหวะภาพก่อน

คำสั่ง core `VIEW <skillId>`, `LEARN <skillId>`, `CAST <skillId>` ใช้จากโหมด EXPLORE ส่วนหน้า Skill เป็น `OverlayMode.SKILLS` จึงไม่เพิ่ม `GameMode` ใหม่ `ActionOutcome` เก็บ Mana/Max Mana/WP/โบนัสที่รอใช้ก่อนและหลัง รวมถึงผลเรียน/เปิดใช้สกิล แล้ว animator จัดค่าบน HUD ตามจังหวะภาพโดยไม่แจก Mana หรือ WP ซ้ำ

ข้อมูล Swing ถูกอัปเดตบน Event Dispatch Thread ผ่าน key bindings และ Swing Timer เป้าหมายประมาณ 30 FPS ไม่มี sleep รอแอนิเมชันบน UI thread

## แผนต่อจากฐานนี้

ลำดับพัฒนาใหม่อยู่ที่ [PHASE_PLAN](PHASE_PLAN.md) และจุดตรวจของผู้เล่นอยู่ที่ [PLAYTEST_GUIDE](PLAYTEST_GUIDE.md) ทุกงานโค้ดใช้ Antigravity ผ่าน agy.exe CLI ส่วน Codex คุมงาน ตรวจ และแพ็กชุดเล่น ไม่ใช้การคุมจอ

0. เฟส 0: ผู้ใช้ตรวจคบเพลิงจากชุด P0-Torch-531977c; ยังไม่ผ่านการยอมรับและยังไม่รวมเข้า main
1. การ์ดสถานะเลเวลอัปและเอฟเฟกต์เปิดทีละใบ
2. หีบอุปกรณ์/สถานะและรายการอุปกรณ์
3. สกิลสุ่มสองสาย หีบสกิล และสกิลซ้ำเพิ่มครึ่ง Base
4. มอนตามเทิร์น จำกัดพื้นที่ ยาม และจังหวะต่อสู้
5. แมพสุ่มทั้งผังและขนาด พร้อมการวางของ/มอน/หีบและการรับประกันทางจบ
6. ห้องเสี่ยงแลกรางวัลและสมดุล
7. ทดสอบรวม ปรับเอกสาร/diagram และแพ็กส่งหลังผู้ใช้ยอมรับ

Mana/Skill อยู่ในรุ่นที่เล่นได้แล้ว การ์ด หีบ สกิลสุ่ม มอนเดินไล่ และแมพสุ่มเป็นขอบเขตที่รับไว้สำหรับเฟสถัดไป ยังไม่ใช่ฟีเจอร์ที่ทำเสร็จ Relic defer ส่วนร้านค้า เงิน save/load multiplayer และชั้นใหม่ยังไม่เพิ่มในรอบนี้
