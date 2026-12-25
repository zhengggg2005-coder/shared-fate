# 命运共同体 / Shared Fate

Minecraft Java 26.3 · Fabric · Java 25

一个独立的联机挑战模组。不同地点的队友共用一份36格背包，但不共享生命值、饥饿值、装备或末影箱。1.1.1 加入倒地救援：队友真正死亡才会清空共享物品。

## 安装和开始

1. 备份存档；建议新建专用挑战世界。
2. 使用 Minecraft Java 26.3、Fabric Loader 0.19.5、Java 25 和兼容的 Fabric API（构建使用 0.169.4+26.3）。将 `shared-fate-1.1.1.jar` 放到房主客户端或独立服务端的 `mods` 目录。使用这个模组时，其他玩家不必为本模组单独安装客户端。
3. 模组默认关闭。所有生存/冒险玩家先清空个人背包和快捷栏、结束合成并关闭容器，管理员执行 `/sharedfate enable`。
4. `/sharedfate status` 查看状态；关闭前务必处理倒地队友、把共享背包存入箱子并退出菜单，再执行 `/sharedfate disable`。关闭挑战后才能安全卸载。

## 1.1.1 倒地求救

- 普通致命伤害先使共享成员倒地，保留原来的物品。服务器将他固定在倒地位置，使用一格爬行姿势和原版发光轮廓，方便同一维度附近的队友隔墙找人（轮廓须在原版实体追踪范围内）。
- 倒地玩家不能移动、拾取、攻击、使用物品或操作背包；救援窗口为1200个服务器 tick（正常20 TPS约60秒）。若最后一名仍能行动的共享队员也遭受普通致命伤害，所有倒地成员当场死亡，共享背包只清空一次；非参与者不计入救援者，也不受团灭影响。
- 活着的队友在2.5格内、视线无遮挡并持续潜行5秒，屏幕下方显示进度条。松开潜行、走远或离开视线都会重置进度；多个队友不会叠加加速。
- 救起来后恢复2颗心（4点生命），共享背包不清空。倒地者可以输入 `/sharedfate giveup` 主动放弃。
- 超时、主动放弃或倒地时断线会进入真实死亡；此时共享背包才清空。原版虚空及管理员 kill 直接死亡。若服务器关闭或崩溃时仍倒地，存档标记会在重新加入共享时完成死亡，避免反复离线绕过代价。
- 暂未独立验证真实两台电脑的局域网客户端视角、所有第三方背包模组的兼容性。优先使用新测试世界。

## 游戏规则

- 生存、冒险模式队友共享36格（27格主背包 + 9格快捷栏），一人拾取、消耗或丢出的物品会反映在所有成员背包中。
- 生命值、饥饿值、盔甲、副手、末影箱均个人独立。真实死亡后共享物品及临时鼠标/合成菜单物品清空；普通单人真实死亡不会杀死其他队友；全队同时倒地则按上面规则团灭。箱子等持久容器不受影响。
- 新加入时如果个人背包有物品，会等待清空后自动参与，不直接删除这些物品；不同存档独立。

## English quick start

Shared Fate is a host-side Fabric multiplayer challenge for Minecraft Java 26.3 (Java 25). The challenge is disabled by default. Install the mod and compatible Fabric API on the host or dedicated server. Separate client installations are not required for this mod.

Empty personal backpacks, close menus, then an administrator runs `/sharedfate enable`. Survival/adventure participants share 36 backpack/hotbar slots; health, hunger, armor, offhand, and ender chests stay personal.

**Against ordinary lethal damage, a player is incapacitated first.** Spot their glowing crawling pose within normal entity tracking range. A living teammate must continuously sneak within 2.5 blocks with clear line of sight for 5 seconds. The action bar shows progress, which resets on interruption. Revive restores two hearts and preserves shared inventory. The downed window lasts 1,200 server ticks (about 60 seconds at 20 TPS). Run `/sharedfate giveup` to forfeit; expiry, forfeiture, or disconnect during incapacitation triggers true death. Void/admin kill bypass the rescue window. Outstanding markers prevent a restart from bypassing an unfinished death. Ordinary individual true death clears the shared inventory without killing teammates. When the final standing shared participant takes ordinary lethal damage, all downed teammates die immediately and the shared inventory is cleared exactly once. Nonparticipants and persistent containers are unaffected.

Use `/sharedfate status` to inspect the challenge. Resolve all incapacitated players, empty the shared inventory into containers, and close menus before `/sharedfate disable`. Back up your world before enabling or upgrading. Real separate-computer LAN rendering and third-party inventory mod integration still need testing.

## 从源码构建 / Build from source

使用 JDK 25，将 JAVA_HOME 和命令行 Java 指向 JDK 25。Gradle Wrapper 固定为 9.8.2；首次构建需官方 Gradle/Fabric 依赖。

Windows: `gradlew.bat build`  
Linux/macOS: `./gradlew build` (set executable permission with `chmod +x gradlew` if needed).

Output: `build/libs/shared-fate-1.1.1.jar` (do not install the sources JAR).

For isolated automated rescue verification, see `qa/README.md`. The test source is intentionally not included in the released mod.

## 反馈 / Support

See CONTRIBUTING.md for reproducible bug reports. This is an unofficial project.
