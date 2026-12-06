> ปรับความอ่านง่ายล่าสุด: ชื่อทุก rarity ใช้เนื้ออักษรสีสว่างทึบ Normal ใช้ keyline มืด ส่วน Rare/Epic/Legendary ใช้ขอบสีลดความสว่าง ไม่ใช้ข้อความกลวงหรือ glow ซ้อนหลายชั้น ขอบหนึ่งพิกเซลตามตัวอักษรและ clip ภายในพื้นที่ชื่อ
> ItemArtCatalog/ItemArtPainter ใช้ภาพไอเทม 15 แบบ ป้าย Normal, Rare, Epic และ Legendary ใช้สีและเครื่องหมาย 1–4 ดวงร่วมกันในหน้าการ์ด กระเป๋า ร้านค้า และฟิวชั่น
> ส่วนเพิ่ม 6 ธันวาคม 2026: RoleAsciiArt เพิ่ม silhouette Archer/Brute/Venom Crawler/Mage พร้อม recoil/lunge pipeline เดิมและ mask ทึบบังผนัง มุมมอง/ขนาดมอนยังต่อเนื่อง; Skills มีช่อง 1–4 และ HUD แสดง POISON/BRACE เฉพาะขณะมีสถานะ ดูกติกาที่ [GAME_DESIGN](GAME_DESIGN.md)
# แนวทางภาพและ UI — Swing v2 (Release)

หน้าจอหลักคือ **Layout B: ฉากใหญ่ HUD น้อย** มุม First Person ASCII สี วาดด้วย Java2D ใน Swing รองรับหน้าต่างตั้งแต่ `1024×720` ถึง `1440×900+` ไม่เพิ่มแถบ debug หรือ tutorial clutter บน HUD ถาวร

![ตัวอย่างฉาก ASCII และ HUD](images/gameplay.png)

ไฟล์ตัววาดและธีมอยู่ใน `src/dungeon/swing/render/` ส่วนเมนูหลักอยู่ใน `src/dungeon/swing/menu/`

## 1. ฉาก คบเพลิง และภาพ ASCII

- `SceneRenderer.java`: ray/DDA projection (รองรับระยะทางเดินของแผนที่ใหญ่สุด `45×31`), depth-buffer การบังด้วยผนัง/ประตู, ฉากมอน/หีบ/ไอเทม/ประตู
- `AsciiArt.java`: art/mask ของมอน (รวมท่าปกติและ `GOBLIN_CLOSE_WINDUP` ยกปังตอง้างตี), หีบปิดแบบกลางเหมือนกันทุกประเภท และหีบเปิด, มือ/ดาบ/ของบนพื้น
- `WallTorch.java`: คบเพลิงติดผนัง 4 เฟรม (เปลวไฟ/หัวพันผ้า/ด้ามไม้/ขายึดเหล็กใช้พิกัดผนังชุดเดียวกันเพื่อให้ต่อกันทุกระยะและบังหลังผนังถูกต้อง)
- `ScenePalette.java`: สีฉาก/วัสดุ, สี `goblin_elite` (บรอนซ์ทอง/แดงเข้ม) แยกจาก Goblin ปกติ, สีป้าย `[Guard]` / `[ELITE - ATTACK TO ENGAGE]` / `! WINDING UP`, และสีขอบหีบเสี่ยง (`chest_cursed_closed` / `chest_elite_closed`) ที่เหมือนกันทั้ง 3 ประเภทหีบ
- glyph ของฉากใช้ monospace เพื่อคงสัดส่วนเส้น/ช่องว่าง ห้ามแทนด้วยฟอนต์สัดส่วน

## 2. มอน, การเคลื่อนที่ตามเทิร์น และแอนิเมชัน

- มอนใช้ art หลักขนาด `48×31` ชุดเดียว project แบบต่อเนื่องตามระยะ พร้อม texture cache ที่จำกัดขนาด (ป้องกันการหดกระโดดเมื่อเดินเข้าใกล้ — ตรวจทุก build ด้วย `MonsterVisualVerifier` 202 frames)
- แอนิเมชันใน `GameAnimator` และ `Presentation` อ้างอิงมอนด้วย `enemyId` คงที่ แสดงการก้าวเดินระหว่างช่องแบบทศนิยม (`Phase.ENEMY_STEP`), ท่าง้างเตือน (`! WINDING UP`), ลำดับการโจมตีของมอนหลายตัว, recoil และ death
- สูตร HP/ATK/DEF/EXP/WP และผลเทิร์นคำนวณใน core (`Game`) เพียงครั้งเดียว `GameAnimator` และ `SceneRenderer` เป็นฝั่งแสดงผลเท่านั้น ห้ามคำนวณ damage ซ้ำจาก `Timer`

## 3. ฟอนต์และตัวเลข (คงเดิมตามที่ผู้ใช้เลือก)

- ตัวอักษร UI ใช้ **Pixelify Sans** ที่รวมใน `resources/fonts/PixelifySans.ttf` พร้อมใบอนุญาต SIL OFL (`OFL.txt`)
- ช่วงตัวเลข (HP, Mana, EXP, Level, ATK/DEF, ดาเมจ, ค่าคำสาป, Seed) ใช้ฟอนต์ monospace ตัวหนา (`Consolas → Cascadia Mono → DejaVu Sans Mono → Monospaced`) ผ่าน `UiTheme.drawText()` คู่ `UiTheme.textWidth()` เพื่อให้ตัวเลขอ่านชัดโดยคงบรรยากาศ pixel ของตัวอักษร

## 4. HUD, Minimal Map และระบบสีสองชั้นที่ไม่สับสน

- **แถบบน:** ชั้น/โซน (ซ้าย) · ทิศ (กลาง) · `Skill [E]   [I] Inventory   [M] Map   [F3] Log` (ขวา; ปิดคลิกชั่วคราวขณะ `REWARD`/`RISK_CONFIRM`/จบเกม)
- **HUD ล่าง:** HP สีแดง → Mana สีขาว → Level/EXP สีฟ้า → สรุป ATK/DEF/อุปกรณ์/กุญแจ (ไม่มีปุ่ม Help/Tutorial/Debug)
- **Minimal Map (`M`):** แสดงเฉพาะชื่อชั้น ผังพื้นที่ที่สำรวจแล้ว (กำแพง พื้น ประตู บันได) และตำแหน่ง/ทิศผู้เล่น ปรับขนาด cell อัตโนมัติให้พอดีหน้าจอครบทั้ง `Small (25×19)`, `Medium (35×25)` และ `Large (45×31)` โดยไม่เติม legend/พิกัด/สัญลักษณ์หีบ/ของ/มอน
- **Log (`F3`):** แสดง `Seed` และขนาดแผนที่ไว้ที่หัวหน้าต่าง Log ตลอดรอบ (แม้ประวัติเกิน 250 บรรทัด) เพื่อไม่เพิ่มข้อมูลรกบน HUD ถาวร
- **การแยกสีประเภทหีบ vs สี Rarity การ์ด:**
  - **เอฟเฟกต์เปิดหีบ & หัวหน้าต่างรางวัล:** Equipment = **แดง**, Status = **เขียว**, Skill = **ฟ้า**, Level Up = **ทอง**
  - **ขอบและพื้นหลังการ์ด (แสดงเฉพาะหลังเปิดทีละใบ):** Normal = **ขาว**, Rare = **ฟ้า**, Epic = **ม่วง**, Legendary = **แดง** (พร้อมเอฟเฟกต์แสง/burst สีแดงหลังพลิกการ์ดเท่านั้น)
- **หน้าต่าง Cursed Chest (`RISK_CONFIRM`):** ออกแบบแบบกระชับตามแนว minimal pixel UI — แสดงชื่อ `Cursed Chest`, ค่าใช้จ่ายและค่าก่อน→หลัง (`HP` หรือ `Mana`), คำรับรองรางวัลที่ดึงจาก config จริง, และปุ่ม `Pay ... & Open [Enter]` vs `Leave [Esc]` โดยตัดป้าย/ย่อหน้าซ้ำซ้อนออกทั้งหมด

## 5. การตรวจภาพอัตโนมัติและงานตรวจด้วยตา

![คบเพลิงก่อนและหลังแก้](images/torch-before-after.png)

`Build.ps1 -VerifyAll` ส่งออกภาพ PNG จากตัววาด Swing จริง (headless) ไว้ใน `build/*-previews/` ครบทุกสถานะ:
- `build/monster-visual-previews/` (202 frames ต่อเนื่อง)
- `build/reward-previews/`, `build/chest-previews/`, `build/skill-previews/`, `build/enemy-turn-previews/`, `build/dungeon-gen-previews/`, `build/risk-reward-previews/`
- `build/final-release-previews/` (ภาพหน้าจอหลักทุกสถานะ, risk modal รุ่นกระชับที่ `1024×720` และ `1440×900`, และภาพ Minimal Map ที่สำรวจแล้วครบทั้ง 3 ขนาด `25×19` / `35×25` / `45×31`)

การตรวจด้วยตาจริงบนจอ Windows/DPI scaling ยังเป็นงานทดสอบด้วยมือที่แนะนำ (ยังไม่ถือว่าผ่านจนกว่าผู้ใช้จะรายงาน)
