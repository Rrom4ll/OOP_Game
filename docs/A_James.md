> สถานะ 6 ธันวาคม 2026: รักษาการแบ่งงาน/branch ของทีมตามบันทึกนี้ งานขยายล่าสุดแยกใน codex/endless-progression; audio ของเพื่อนอยู่ feat/dark-fantasy-audio ยังไม่รวม main รายการกติกา/คลัง/ชั้นล่าสุดให้อ้าง [GAME_DESIGN](GAME_DESIGN.md) และ [TEAM_WORKFLOW](TEAM_WORKFLOW.md)
# James — โลกเกม ภาพ และการรวมระบบ

ความรับผิดชอบของ A (James) ในรุ่น **Swing v2 — Floor 1: The Sunken Ward**; สถานะด้านล่างระบุว่าระบบมีอยู่ใน repository แล้ว **ไม่ใช่การระบุว่า James เป็นผู้เขียนโค้ดที่พัฒนาผ่าน Antigravity/Codex**

## ส่วนที่ดูแล

| ส่วน | ไฟล์หลัก |
|---|---|
| โลกและแผนที่สุ่ม | `src/dungeon/Game.java`, `DungeonMap.java`, `Direction.java`, `Door.java`, `DungeonMapFactory.java`, `ProceduralDungeonGenerator.java`, `FixedFloor1MapFactory.java`, `DungeonValidator.java`, `DungeonSizePreset.java`, `DungeonGenerationConfig.java` |
| AI เทิร์นโลก | `EnemyBehavior.java`, `PursuerBehavior.java`, `GuardBehavior.java`, `EnemyTurnScheduler.java`, `EnemyTurnContext.java`, `EnemyPathfinder.java`, `EnemyAiConfig.java` |
| ปุ่มและหน้าต่าง | `src/dungeon/swing/SwingMain.java`, `GameWindow.java`, `GamePanel.java`, `GameController.java`, `ReviewScenarioLauncherMain.java` |
| จังหวะภาพ | `ActionOutcome.java`, `GameAnimator.java`, `Presentation.java`, `RewardUiState.java`, `MessageFeed.java` |
| ภาพ ASCII / UI | `SceneRenderer.java`, `AsciiArt.java`, `ScenePalette.java`, `WallTorch.java`, `OverlayRenderer.java`, `RewardOverlayRenderer.java`, `UiTheme.java` |
| รวมงาน / แพ็ก / ทดสอบ | `Build.ps1`, `scripts/launch/`, `.github/workflows/verify.yml`, `test/SwingVerification.java`, `test/MonsterVisualVerifier.java`, `test/EnemyTurnVerification.java`, `test/DungeonGenerationVerification.java`, `test/FinalIntegrationVerification.java` |

Core กติกาและเทิร์นโลกอยู่ใน `dungeon` ส่วน renderer และ `GameAnimator` อ่านผลเพื่อแสดงภาพเท่านั้น ห้ามหัก HP/Mana หรือแจกรางวัลซ้ำจาก `Timer` การเปลี่ยน API ที่เกี่ยวกับ `Player`/`Item`/`Reward`/`Skill` ต้องประสานกับ Jezz และอัปเดต `PROJECT_PLAN.md`

## ระบบที่มีแล้วใน Repository (Phases 0–7)

- [x] โลกด่านแรกแบบสุ่มผังและขนาด (`25×19` / `35×25` / `45×31`) พร้อม `DungeonValidator` และคง `--fixed-map` สำหรับ regression
- [x] ปุ่มทันที, หน้าต่าง Swing ปรับขนาดได้, ฉาก First Person, คบเพลิง 4 เฟรม (`WallTorch`) และมอนขยายต่อเนื่อง
- [x] แอนิเมชันการเดินมอน (`ENEMY_STEP`), ท่าง้างเตือน (`WINDUP`), หีบเปิด 3 สี (แดง/เขียว/ฟ้า), การ์ดพลิกทีละใบ + Legendary burst, และหน้าต่าง `Cursed Chest` แบบกระชับ
- [x] HUD กระชับ, Minimal Map ปรับสเกล 3 ขนาด, Log (`F3`) แสดง Seed/ขนาดแผนที่ที่หัวหน้าต่าง, ฟอนต์ Pixelify Sans + ตัวเลข monospace หนา
- [x] Build พกพาพร้อมตัวเปิดแยก `Play.vbs` และ `ReviewScenarios.vbs` + ชุดตรวจอัตโนมัติ 11 suites แบบ fail-fast

## งาน Review ด้วยมือและงานนำเสนอของ James (ยังไม่ได้ทำ — Manual Unperformed)

- [ ] อ่านโค้ดจริงช่วง `Game → ActionOutcome → GameAnimator → SceneRenderer` และ `ProceduralDungeonGenerator → DungeonValidator` แล้วอธิบายลำดับได้
- [ ] เปิดเล่นจริงจาก `release\Play.vbs` (หลาย seed) และ `release\ReviewScenarios.vbs` บนจอ Windows เพื่อตรวจทางแยก คบเพลิง การบังมอน แอนิเมชัน และตัวเลขที่ `1024×720` กับจอใหญ่/DPI scaling
- [ ] ตรวจความอ่านง่ายของ Minimal Map ทั้ง 3 ขนาด, หน้าต่างการ์ดรางวัล และหน้าต่าง `Cursed Chest` รุ่นกระชับบนจอจริง
- [ ] ทบทวนแผนภาพ Mermaid ใน [PROJECT_PLAN](PROJECT_PLAN.md) และ [CLASS_REFERENCE](CLASS_REFERENCE.md) เพื่อเตรียมนำเสนอส่วนโลก/AI/Presentation
- [ ] ประสานขอบเขตชั้นสองและ rubric รายวิชาร่วมกับ Jezz ก่อนเริ่มงานนอกขอบเขต Floor 1

ใช้ branch `feat/world-view`; ก่อนทำงานต่อให้ดึง `origin/main` ล่าสุดเข้า branch ตาม [TEAM_WORKFLOW](TEAM_WORKFLOW.md) เช็กลิสต์รวมอยู่ที่ [CHECKLIST](CHECKLIST.md) และ API อยู่ที่ [PROJECT_PLAN](PROJECT_PLAN.md)
