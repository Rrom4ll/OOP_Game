# ทดลอง The Sunken Ward

บน Windows เปิด `release/Play.vbs` เพื่อเข้าเมนูหลัก หรือเปิด `game.jar` ที่โฟลเดอร์หลักด้วย Java 21 ขึ้นไป เปิด `ReviewScenarios.vbs` ข้าง JAR เพื่อเลือกฉากทดสอบโดยตรง ชุดพกพามีตัวเปิดทั้งสองแบบพร้อม Java

## เลือกฉากตามระบบ

| ระบบ | รหัสฉากในตัวเปิดทดสอบ |
|---|---|
| บอส ร้านค้า และฟิวชั่น | `warden-arena`, `merchant-stall`, `fusion-table` |
| กระเป๋า สกิล และอุปกรณ์ | `inventory-capacity`, `tactical-loadout`, `duplicate-surge` |
| การ์ด หีบ และห้องเสี่ยง | `reward-rarities-queue`, `chests-three-types`, `optional-risk-rooms` |
| AI และผังสามขนาด | `pursuit-and-guard`, `map-small`, `map-medium`, `map-large` |

จาก PowerShell ใช้ `.\release\Play.cmd --scenario fusion-table` เพื่อเข้าฉากทันที ใช้ `.\release\Play.cmd --list-scenarios` เพื่อดูรายชื่อฉากล่าสุด

## Gate Warden

เปิดไฟล์ **ReviewScenarios.vbs** ข้าง game.jar แล้วเลือก **Gate Warden - Floor 5** ฉากนี้มีหอก เกราะหนัง Brace และยาฟื้น HP สองขวด เปิดตรงด้วย --scenario warden-arena ได้

ลองอ่านท่าทางของบอสจากฉากจริง ใช้พื้นที่ในห้องและเสาสี่ต้น ทดลองเข้าบันไดขณะที่บอสยังอยู่ จากนั้นชนะและลงบันไดเพื่อจบฉาก

## พ่อค้าเร่

เลือก **Wandering Merchant** ใน ReviewScenarios แล้วกด T ซื้อของหนึ่งชิ้น ปิดและเปิดร้านอีกครั้งเพื่อดูสถานะ Sold กับราคาเดิม ใช้ ←/→ สลับ Buy/Sell และลองขายของสำรอง ตรวจว่า Gold และกระเป๋าเปลี่ยนตามราคาในหน้าต่าง

## โต๊ะฟิวชั่น

เลือก **Fusion Table** ใน ReviewScenarios แล้วกด F กด Enter เลือก Iron Sword Normal ชิ้นที่สวมอยู่ ดูตัวอย่าง Iron Sword Rare ที่ใช้ iLv ของดาบชิ้นที่สูงกว่า แล้วกด Enter เพื่อรวมและสวมผลลัพธ์อัตโนมัติ หรือเปิด Inventory เลือกดาบ แล้วกด F เพื่อตั้งเป็นชิ้นแรกจากกระเป๋า ในฉากมี Iron Sword Rare อีกเล่มให้รวมต่อเป็น Epic พร้อมคู่เกราะ Rare และ Mana Potion Epic ให้ลอง เลือก Healing Potion ปกติสองขวดเพื่อดูผลรวม 20 HP

## เมนูและรอบปกติ

ที่หน้าเมนูหลัก เปิด **Settings** ปรับระดับเสียงหรือ Mute แล้วกด Done เริ่มรอบใหม่เพื่อตรวจว่าค่าเสียงถูกนำไปใช้ กด Esc เพื่อเปิด Pause แล้วเลือก Quit เพื่อกลับเมนูหลัก

เลือก **New Run** เพื่อเริ่มชั้น 1 ไปถึง Warden บนชั้น 5 ด้วยอาวุธ สกิล และ HP ที่สะสมมาเอง เมื่อชนะแล้วลงชั้น 6 ได้ทันที ลอง **Skill Hotkeys & Full Bags** เพื่อทดสอบปุ่ม 1–4, ของเต็ม, การสลับของ และการเก็บรางวัลหีบไว้เลือกทีหลัง

เมื่อต้องการรายงานผล ให้ระบุรุ่นหรือ `BUILD-INFO.json`, Seed จาก F3, ชั้น, คำสั่งที่กด, ผลที่คาด และสิ่งที่เกิดขึ้นจริง ชุดพกพามี `RESULT.txt` สำหรับจดผล
