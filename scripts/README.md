# Scripts

- `build/Build.ps1` — implementation ของ compile, JAR, jlink runtime, 13 verification suites และ verification.json
- `launch/` — ต้นฉบับ Play / ReviewScenarios / Launch / README; build คัดลอกไป release แบบ flat เพื่อย้ายโฟลเดอร์แล้วเล่นได้
- `test/Verify.ps1` — เรียก build + Verify All
- `playtest/Export.ps1` — ส่งออก packet ใหม่พร้อม runtime/TEST-THIS/RESULT/BUILD-INFO; ไม่ทับรุ่นเก่า ตรวจ commit/JAR/ผลตรวจให้ตรงกัน

Root `Build.ps1` คงเป็น wrapper เพื่อให้คำสั่งเดิมและ CI ใช้ได้ ข้อมูลสร้างอยู่ build/release และ CLI logs ของ Antigravity อยู่ supervision (ทั้งหมด ignored)