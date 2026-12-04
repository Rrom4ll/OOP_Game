# James — โลกเกม ภาพ และการรวมระบบ

ความรับผิดชอบของ A (James) หลังนำ Swing v2 เป็นฐานหลัก; สถานะนี้บอกว่าระบบมีแล้ว ไม่ใช่การระบุว่า James เป็นผู้เขียนทุกไฟล์

## ส่วนที่ดูแล

| ส่วน | ไฟล์หลัก |
|---|---|
| โลก/การเชื่อมกติกา | `src/dungeon/Game.java`, `DungeonMap.java`, `Direction.java`, `Door.java` |
| ปุ่มและหน้าต่าง | `src/dungeon/swing/GameController.java`, `GameWindow.java`, `GamePanel.java` |
| จังหวะภาพ | `ActionOutcome.java`, `GameAnimator.java`, `Presentation.java` ใน package dungeon.swing |
| ภาพ ASCII/UI | `SceneRenderer.java`, `AsciiArt.java`, `OverlayRenderer.java`, `UiTheme.java` ใน package dungeon.swing |
| รวมงาน/แพ็ก | `Build.ps1`, `launcher/`, `.github/workflows/verify.yml` |

Core กติกาอยู่ใน Game ส่วน renderer อ่านสถานะเพื่อวาด ห้ามหัก HP/เพิ่ม EXP จากเฟรมภาพ การเปลี่ยน API ของ Player/Item ต้องคุยกับ Jezz และอัปเดต PROJECT_PLAN

## ฐานที่มีแล้ว

- [x] โลกด่านแรก กุญแจ/ประตู discovery และบันไดจบด่าน
- [x] ปุ่มทันที หน้าต่าง Swing ฉาก First Person และ overlay
- [x] ภาพต่อสู้/การเคลื่อนกล้อง HUD กระชับ แผนที่เรียบ และ Log ด้วย F3
- [x] ฟอนต์ตัวอักษร/ตัวเลขอ่านชัดขึ้น และมอนขยายต่อเนื่องเมื่อเข้าใกล้
- [x] Build แบบ portable และชุดตรวจอัตโนมัติ

## งาน review / งานต่อไป

- [ ] อ่าน Game → ActionOutcome → GameAnimator → SceneRenderer แล้วอธิบายลำดับได้
- [ ] เล่นตั้งแต่เริ่มจนจบ ตรวจทางแยก ประตู การบังมอน และแอนิเมชันบนจอจริง
- [ ] ตรวจ HUD/Map/Inventory/Log ที่หลายขนาดหน้าต่างและ scaling ที่ใช้
- [ ] ทำ diagram ส่วนโลก/controller/presentation ให้ตรง implementation
- [ ] ประสานขอบเขตชั้นสองกับ rubric และ Jezz ก่อนเพิ่มระบบ

ใช้ branch `feat/world-view`; ก่อนทำต่อให้นำ `origin/main` ล่าสุดเข้า branch ตาม [TEAM_WORKFLOW](TEAM_WORKFLOW.md) เช็กลิสต์รวมอยู่ที่ [CHECKLIST](CHECKLIST.md) และ API อยู่ที่ [PROJECT_PLAN](PROJECT_PLAN.md)
