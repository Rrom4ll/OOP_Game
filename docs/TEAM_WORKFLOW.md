# ทำงานร่วมกัน — Java OOP_Game

อัปเดต 6 ธันวาคม 2026 งานเกม Java อยู่ OOP_Game ไม่ใช่ Unity OOP223-game

## Branch ที่ต้องรักษา

- main รุ่นก่อนงานนี้ `5902692` คงให้ทีมใช้งานได้
- `codex/endless-progression`: งาน endless/rarity/slots/content/scripts/docs ใน worktree แยก ตรวจแล้วส่ง draft PR ให้ review
- `feat/dark-fantasy-audio`: งานของ Jesdakorn Haikam พบที่ `b49e026` อิง `23c0d79`; ยังไม่ merge รุ่นนี้ แก้ GameController/GameAnimator/GamePanel/GameWindow/OverlayRenderer และเพิ่ม SoundManager/audio assets
- รักษา `feat/world-view`, `feat/player-combat` และ phase/integration branches เดิม ไม่ reset/rebase/force-push branch เพื่อน ไม่ย้าย worktree หลักของเพื่อน

ไฟล์ Swing ที่ทับกันต้องรวมตามหน้าที่: core emit ActionOutcome แล้ว animator/audio อ่าน beat เดียวกัน ไม่ให้เสียงหรือ Timer เรียก damage/turn ซ้ำ งานนี้เพิ่ม FLOOR_DESCENDED จึงต้องคง hook นี้ตอนรวมเสียงหลัง team review

## ตรวจและส่งงาน

```powershell
.\Build.ps1 -VerifyAll
# ตรวจ git status / diff ก่อน commit เฉพาะ source/resources/test/scripts/docs/AGENTS
# หลัง commit + VerifyAll สำเร็จตรง HEAD จึง export packet ใหม่
.\scripts\playtest\Export.ps1 -Destination 'C:\path\to\new-packet'
```

Root Build.ps1 ยังคงคำสั่งเดิม Implementation อยู่ scripts/build; assets launcher อยู่ scripts/launch; script test อยู่ scripts/test; export อยู่ scripts/playtest

Build ต้องรันครบ 13 suites แบบ fail-fast รวม resource/license/hash/fixtures; ห้าม skip suite เพราะ fail หรือทำ fixture production ให้ย้อนกติกาเก่าเพื่อผ่าน แยก focused regression กับ production tests ชัดเจน ไม่ commit build/, release/, supervision/, runtime, JAR, ZIP หรือ log

ผล automated verification ไม่แทน manual user playtest ส่ง packet พร้อม TEST-THIS.txt, RESULT.txt และ BUILD-INFO.json และคง packets รุ่นก่อนทั้งหมด

Codex เขียนโค้ดและ integrate ได้ตามคำสั่งล่าสุด ใช้ Antigravity Claude ผ่าน CLI ช่วยงานอย่างมีขอบเขต ไม่คุมจอ ไม่ให้ Ant commit/push และเก็บ transcript ใน ignored supervision/