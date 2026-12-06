# Git และการตรวจ

`main` เป็นรุ่นปัจจุบันของเกม Java การแก้กติกาและ UI ใช้สาขางานจาก main และรัน `.\Build.ps1 -VerifyAll` ก่อนรวม รักษาสาขางานของสมาชิกทีมและใช้การ push ปกติ

- `src/dungeon/game/` ถือสถานะผู้เล่นและประมวลผลหนึ่งครั้งต่อเทิร์น Swing อ่าน `ActionOutcome` และ `EnemyTurnEvent` เพื่อแสดงภาพและเสียง
- `game.jar` ที่โฟลเดอร์หลักคือไบนารีสำหรับเปิดเล่น ใช้รุ่นเดียวกับโค้ดที่ส่งขึ้น main รัน Build เพื่ออัปเดต `release/game.jar` และตัวเปิดให้ตรงกับโค้ด ส่วน `build/`, `release/`, runtime, ZIP และ log เป็นผลสร้างในเครื่อง
- `scripts/playtest/Export.ps1` ใช้ผลตรวจที่ตรงกับ commit และ SHA-256 เพื่อสร้างชุด Windows ใหม่พร้อม Java, `TEST-THIS.txt`, `RESULT.txt` และ `BUILD-INFO.json`
- ดูกติกาที่ [GAME_DESIGN.md](GAME_DESIGN.md) และขอบเขตที่ทดสอบแล้วที่ [EXECUTION_STATUS.md](EXECUTION_STATUS.md) งานที่รวมแต่ละวันอยู่ใน [CHANGELOG.md](CHANGELOG.md)
