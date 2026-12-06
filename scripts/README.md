# Scripts

- `build/Build.ps1` — implementation ของ compile, JAR, jlink runtime, 19 verification suites และ `build/verification.json`
- `launch/` — ต้นฉบับตัวเปิด Play และสคริปต์ที่ใช้ร่วมกัน บิลด์คัดลอกไป `release/` พร้อม `ReviewScenarios.vbs` จากโฟลเดอร์หลัก
- `test/Verify.ps1` — เรียก build + Verify All
- `playtest/Export.ps1` — ส่งออก packet ใหม่พร้อม runtime/TEST-THIS/RESULT/BUILD-INFO; ไม่ทับรุ่นเก่า ตรวจ commit/JAR/ผลตรวจให้ตรงกัน

Root `Build.ps1` คงเป็น wrapper เพื่อให้คำสั่งเดิมและ CI ใช้ได้ ข้อมูลสร้างอยู่ build/release และ CLI logs ของ Antigravity อยู่ supervision (ทั้งหมด ignored)