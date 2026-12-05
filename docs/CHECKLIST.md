# Checklist — Endless progression

อัปเดต 6 ธันวาคม 2026 บน `codex/endless-progression` ฐาน main `5902692`; [กติกาปัจจุบัน](GAME_DESIGN.md), [ประวัติรายการ P7](history/CHECKLIST_P7.md)

## ทำแล้วและตรวจอัตโนมัติ

- [x] เก็บ main และ branch ทีมไว้ แยก worktree/branch ของงานนี้ ไม่รวม `feat/dark-fantasy-audio` และไม่ force push
- [x] `scripts/build`, `scripts/launch`; root Build.ps1 เป็น wrapper ที่ยังเรียกคำสั่งเดิมได้
- [x] F1 ไม่มีกุญแจ/ประตูล็อก; F2 Copper; F3 Copper→Silver; F4+ สามชนิดเดิม มีโอกาส prefix สั้นลง
- [x] สุ่มผังทุกชั้น ขนาด F1–2 17×13, F3–4 25×19, F5–8 35×25, F9+ 45×31 ตรวจ key/door จำนวนตรงกัน ไม่มี key หลัง lock ตัวเอง ไม่มี future key เข้าถึงก่อน และบันไดไปถึงได้
- [x] ลงชั้นเรื่อย ๆ เก็บ Player/ทรัพยากร/บิลด์/บัฟ/cooldown ไม่ฮีลฟรี ล้างกุญแจ/AI เก่า; ตายล้างรอบ
- [x] ดองหีบได้ ใช้เลเวลตอนเปิด แยก seed ตามชั้น/หีบ เก็บ offer ครั้งเดียว
- [x] rarity ตามเลเวล เพดาน L20 ไม่ reroll เพื่อให้ pool เล็กดูหลากหลาย ไม่มี default Rare guarantee
- [x] ช่องสกิลเริ่ม 1 เพิ่มด้วยการ์ดทีละช่อง สูงสุด 4; Learned ไม่หายเมื่อเปลี่ยนช่อง; เปลี่ยนขณะมีภัยไม่ได้
- [x] regular สุ่มข้อเสนอเมื่อเลเวลขึ้นแล้วเรียน WP; chest union เรียนฟรี; duplicate +ครึ่ง Base ของการ์ดแบบไม่ทบต้น
- [x] Surge/Cleave/Brace/Frost Bind/Fire Bolt/Life Drain มีผลจริง พร้อม Mana, targeting, cooldown และการกันใช้ไม่ได้แบบไม่เสียเทิร์น
- [x] อุปกรณ์แปดชนิด มี range/crit/windup/Mana tradeoff; iLv แยก rarity; Potion/Antidote/Bomb ใช้ได้จริง
- [x] Goblin/Guard/Archer/Brute/Crawler/Mage; telegraph, leash, root, poison, หนึ่ง enemy phase; แยกภาพบทบาท
- [x] รักษา pixel text/ตัวเลขอ่านชัด, Minimal Map, คบเพลิงและมอนขยายต่อเนื่อง, ไม่มี Help/debug HUD
- [x] Review scenario `tactical-loadout` สำหรับลอง pool ใหม่/ช่องสกิล/อุปกรณ์/มอนโดยตรง
- [x] ครบ 15 suites รวม ItemArtSeedSizeVerification และ AudioIntegrationVerification; ผลล่าสุดให้ดู EXECUTION_STATUS และ BUILD-INFO ของ packet
- [x] สถิติ 30,000 singleton offers กัน rarity bias; corpus เพิ่ม 1,050 transformed floors; bot คำสั่งจริงสิบชั้น × สามขนาดบังคับ + แบบ progressive ปกติ

## การทดสอบเล่นของผู้ใช้/ทีม — ยังไม่ถือว่าผ่าน

- [ ] เล่น normal run และยืนยันความยาก/ทรัพยากรหลัง F2, F3, F4+
- [ ] ทดลองดองหีบหลังเลเวลขึ้น; ลองหา Normal/Rare หลายรอบ
- [ ] ลองช่องสกิลเริ่มหนึ่งช่อง เลือก Slot card และเปลี่ยนสกิลที่ปลอดภัย
- [ ] อ่านเลข/ข้อความที่ Windows scaling และขนาดหน้าจอจริง
- [ ] ลองหลบ Mage, ระยะ Spear, windup Axe, พิษ/Antidote, Mana tradeoff
- [x] รวมเสียงที่ตรวจแล้วจาก main 4eab0cf เข้า Endless คง hotkeys 1–4 และ turn/animation hooks
- [ ] ผู้ใช้รีวิวและอัปเดต main เองหลังลอง packet ใหม่

บอทสิบชั้นใช้ค่าสถานะทดสอบสูงเพื่อแยกเส้นทางออกจาก balance ไม่อ้างว่าผู้เล่นปกติผ่านสิบชั้นได้แล้ว ชุดบอท geometry เดิมยังเล่นด้วยทรัพยากรจริงและกติกาปัจจุบันใน fixture เฉพาะ

## พักไว้

Relic/Relic slots, save, shop/currency, multiplayer, meta power หลังตาย (เสียงจาก main รวมใน Endless แล้ว; เก็บ branch เพื่อนเดิมไว้)
- [x] AudioIntegrationVerification: hotkeys 1–4/anti-repeat, audio settings free turns, typed spell/bomb/poison/level cues, single impact/strike beats และการลงชั้น
- [x] ทดลองเปิดอุปกรณ์เสียงจริงและส่ง playback/mute/volume/restart/close ด้วย CLI (คุณภาพ/ความดังที่ผู้ใช้ฟังจริงยังรอผล)

## ภาพ/ขนาด/Seed — 6 ธันวาคม 2026

- [x] ภาพไอเทม 16 รูปทรงแยกตาม artId; ภาพถืออาวุธทั้ง 5 แบบใน idle/windup/strike/recover
- [x] ภาพใน Inventory และการ์ดอุปกรณ์ที่เปิดแล้ว; คงตัวการ์ดที่ยังไม่เปิดเป็นความลับ
- [x] corpus 3,000 floors ตรวจขนาด/เส้นทางหลังแปลง; Compact มีของต้นเกม หีบปกติ/ต้องสาป/Elite ที่เลือกข้ามได้
- [x] รหัส Seed 8 ตัวใช้ซ้ำได้ใน CLI/Review launcher; Log/หน้าตาย/Terminal ใช้รหัสเดียวกัน ทดสอบ round-trip 10,000 ค่า
- [ ] ผู้ใช้ลอง packet ใหม่และให้ความเห็นเรื่องภาพไอเทม/ความกระชับชั้นต้น — ยังไม่ถือว่าทดสอบผ่าน

ลดข้อความหน้าการ์ดตาม feedback: เอา Equip vs/กล่องเปรียบเทียบ/หมวดซ้ำ/คำแนะนำซ้ำออก การ์ดอุปกรณ์เหลือระดับ ชื่อ ภาพ ATK/DEF และปุ่มเลือก แยกพื้นที่ภาพกับสถิติไม่ให้ทับกัน

## สกิล / กระเป๋า / หีบ — รอบถัดจาก main 2ecd7fb

- [x] ปุ่ม 1–4 ใช้สกิลตรงจากหน้าเกม; หน้า E แสดงปุ่มจริงในช่อง รายการ และหัวชื่อ พร้อมสถานะสั้นที่อ่านจากกติกาจริง
- [x] เลขกระเป๋าเริ่มใหม่ในแต่ละประเภท ซ้อนของใช้เหมือนกันทีละ 3 ยกเลิก digit shortcuts ใน Swing I
- [x] เส้นขอบชื่อสีแรร์ตามรูปตัวอักษร ไม่มีกรอบป้ายสี่เหลี่ยมเล็ก
- [x] ค่าเริ่มต้น 3 อาวุธ / 3 เกราะ / 5 ของใช้ ไม่รวมของสวม/กุญแจ; ป้องกันรับเกินและถอดอุปกรณ์แล้วล้น
- [x] การ์ด Capacity 4 แบบใน Status เลเวลอัป/หีบ อัปได้เรื่อย ๆ คงข้ามชั้น ล้างหลังตาย
- [x] เปลี่ยนของสำรอง/ทั้ง stack แบบ atomic หรือไม่รับใหม่; X ทิ้งยืนยันก่อน ไม่มี double claim/ลบก่อนตกลง
- [x] Esc ข้ามเลเวลอัปรอบปัจจุบัน; หีบเก็บ offer/reveal/selection เดิมไว้ ไม่จ่าย curse ซ้ำ; รับแล้วหีบหายและเดินผ่านได้
- [x] review inventory-capacity สำหรับลองช่องเต็ม/เปลี่ยน/ทิ้งและสกิลครบ 4 ช่อง
- [ ] ผู้ใช้ทดสอบ packet รุ่นนี้และสมดุลความจุ/ความชัดของเส้นขอบชื่อ — ยังไม่รายงานผล

- [x] แก้ feedback ชื่อไอเทมอ่านยาก: ตัวอักษรทึบสีสว่างทุก rarity ขอบสีเข้มบางและ clip เฉพาะพื้นที่ชื่อ ตรวจภาพรายการ/รายละเอียดที่ 1024/1440
