# AiLink Data Sync

私人 Android 專案：將 AiLink 歷史量測紀錄移轉至 Health Connect。
API 研究停止。逐筆開啟詳細頁並向下捲動，保存原始文字與 CSV/JSON。原始資料、帳號、原廠 APK 不提交。
v0.8 基線：六種 Health Connect 資料類型（體重、體脂、骨重、水分重量、基礎代謝率、可選計算去脂體重）。Android 編譯及手機驗證待完成。自繪圖表、完整捲動、同日多筆、跨 App 去重仍須驗證；不得將候選頁尾視為完整性證明。
編譯：SDK 35、JDK 17、Gradle 8.9。Actions 產生 debug APK。
操作：Android 14+；授權無障礙，選定 AiLink 日曆與月份，擷取後核對備份，設定官方同步開始時間作為截止再匯入。不需要網路權限。