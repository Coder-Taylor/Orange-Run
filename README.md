# Orange Run · 橙子快跑

独立的 Android 橙子跑酷小游戏。它从 HENU Kit 的动态轨道中拆分出来，保留橙子角色、随机障碍、河南大学地标、碰撞回弹、长按蓄力、彩蛋效果和小橙子挑战模式。

## 操作

- 双击轨道区域，让橙子跳跃并触发随机视觉彩蛋
- 长按 150ms 进入蓄力，松手起跳，蓄力越多跳得越高
- 连续触发大彩蛋后，左上角会出现 `TRY?`，点击进入小橙子跑酷
- 小橙子模式支持单击小跳和长按大跳，右上角可以退出

## 构建

需要 Android SDK 35、JDK 17+ 和 Gradle 9.7.1。

```bash
./gradlew assembleDebug
```

APK 输出为 `app/build/outputs/apk/debug/Orange-Run-1.0.0.apk`。

## 目录

- `app/src/main/java/com/codertaylor/orangerun/` 游戏视图、物理轨道、视觉效果和触摸反馈
- `app/src/main/res/drawable/` 校园地标矢量资源
- `checks/KitTrackCheck.java` 桌面 JVM 物理回归检查

项目不包含 HENU Kit 工作台、题库、历史规划文档或签名文件。

## 许可证

MIT License
