# Git, Build และขั้นตอนการทำงาน

อัปเดต 5 ธันวาคม 2026 — อ้างอิงรุ่นส่งมอบ **Swing v2 — Floor 1: The Sunken Ward** (Phases 0–7)

## 1. บทบาทการทำงาน (Autonomous Phase Workflow)

- **Codex + Antigravity CLI (`agy.exe`, Claude):** ตามคำสั่งล่าสุด Codex เขียนและแก้โค้ดได้โดยตรง และมอบงานเขียน/รีวิวที่มีประโยชน์ให้ Antigravity ตามขอบเขต ไม่คุมจอ ไม่ให้ Antigravity ทำ Git หรือแตะโปรเจคอื่น
- **Codex:** รับผิดชอบ task brief, code review, รัน `.\Build.ps1 -VerifyAll`, ตรวจสอบภาพ preview, จัดการ Git (commit/merge/publish ปกติโดยไม่ force push) และแพ็กชุด Playtest
- **นโยบายล่าสุด (5 ธันวาคม 2026):** ผู้ใช้อนุมัติให้ทำต่อครบทุกเฟสจนจบเฟส 7 โดยไม่ต้องหยุดรอ manual user PASS รายเฟส; แต่ผลตรวจอัตโนมัติยังไม่แทนการทดสอบเล่นจริงของผู้ใช้/ทีม
- **เก็บ branch เดิมไว้เสมอ:** รักษา `main`, `codex/roguelike-integration`, `feat/world-view` (James) และ `feat/player-combat` (Jezz) ห้าม force push และห้ามแตะโปรเจกต์ Unity `OOP223-game`

## 2. Build และ Verify All (Fail-Fast)

ต้องมี **JDK 21+ แบบเต็ม** (`javac`, `jar`, `jlink`) แล้วรันจาก root repository บน Windows PowerShell:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\Build.ps1 -VerifyAll
```

สิ่งที่ `Build.ps1 -VerifyAll` ตรวจแบบ fail-fast (ห้ามผ่านเงียบหากไฟล์/fixture/suite หาย):
1. Compile `src/` ด้วย `--release 21` (UTF-8) และตรวจว่ามี `SwingMain.class` และ `ReviewScenarioLauncherMain.class`
2. รวมฟอนต์ `PixelifySans.ttf` และใบอนุญาต `OFL-PixelifySans.txt` เข้า `game.jar` พร้อมตรวจ SHA-256 ตรงกันระหว่าง root และ `release/game.jar`
3. ตรวจ/สร้าง portable Windows `jlink` runtime (`java.desktop` + `legal/`) และคัดลอกตัวเปิดครบชุด (`Play.vbs`, `Play.cmd`, `ReviewScenarios.vbs`, `ReviewScenarios.cmd`, `Launch.ps1`, `README.txt`, `OFL.txt`) เข้า `release/`
4. ตรวจการมีอยู่ของ `test/data/win-route.txt` และคลาสชุดตรวจทั้ง **11 suites** แล้วรันแบบ headless โดยโหลด `release\game.jar` ก่อนบน classpath:
   - `RuleVerifier`, `SwingVerification`, `MonsterVisualVerifier`, `ManaSkillVerification`, `RewardVerification`, `ChestVerification`, `SkillPoolVerification`, `EnemyTurnVerification`, `DungeonGenerationVerification`, `RiskRewardVerification`, `FinalIntegrationVerification`

GitHub Actions (`.github/workflows/verify.yml`) รัน `.\Build.ps1` ซ้ำบน `windows-latest` ด้วย Temurin JDK 21

## 3. การเปิดเล่นและทดสอบฉากแยก

```powershell
.\release\Play.vbs                                         # รอบสุ่มปกติ (ไม่มี debug HUD)
.\release\ReviewScenarios.vbs                              # หน้าเลือกฉากทดสอบแยกต่างหาก
.\release\ReviewScenarios.cmd --scenario optional-risk-rooms
.\release\Play.cmd --seed 2002 --map-size medium
```

## 4. แนวทาง Git สำหรับสมาชิกทีม (`feat/world-view` / `feat/player-combat`)

1. ก่อนทำงานต่อให้ดึง `origin/main` ล่าสุดเข้า branch ของตน (`git fetch origin` → `git merge origin/main`)
2. แก้เฉพาะไฟล์ในขอบเขตและรัน `.\Build.ps1 -VerifyAll` ให้ผ่านครบ 11 suites
3. `git add` เฉพาะ `src/`, `resources/`, `test/`, `launcher/`, `docs/` — **ไม่ commit** `build/`, `release/`, `supervision/`, `*.jar`, `*.zip` หรือ log
4. หากเปลี่ยนกติกา API หรือเพิ่มเนื้อหา ให้อัปเดตเอกสารที่เกี่ยวข้อง (`GAME_DESIGN.md`, `PROJECT_PLAN.md`, `ADDING_CONTENT.md`, `CLASS_REFERENCE.md`, `CHECKLIST.md`) ควบคู่กัน
