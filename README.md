# 命运共同体 / Shared Fate

Minecraft Java 26.3 · Fabric · Java 25

一个独立的联机挑战模组。队友在不同地点使用同一份背包，不会同步生命值、饥饿值，也不会因为队友死亡而被强制杀死。

## 安装和开始

1. 建议备份存档，并新建专用于挑战的世界。不要先在已有长期生存存档启用。
2. 使用 Fabric 26.3、Fabric Loader 0.19.5、Java 25 和兼容此版本的 Fabric API。将 `shared-fate-1.0.0.jar` 放入房主客户端（局域网联机）或独立服务端的 `mods` 文件夹。
3. 该模组默认不启用，命令需有权限（新世界可开启允许作弊）。其他玩家不需要为本模组单独安装客户端，但服务器中其他模组仍然可能要求客户端同步安装。
4. 所有人先把各自背包和快捷栏的物品存放到箱子，并退出容器界面、清空鼠标拿取的物品；管理员执行 `/sharedfate enable`。
5. 使用 `/sharedfate status` 查看状态。要关闭，先把共享背包物品放回箱子、退出菜单并清空临时物品，再执行 `/sharedfate disable`。不要在功能启用时直接移除模组。

## 游戏规则

- 生存、冒险模式队友共享 36 格物品栏（27 格主背包 + 9 格快捷栏）。一人捡到、消耗或丢出的物品会反映在全队同一个物品栏。
- 生命值、饥饿值、盔甲、副手、末影箱均为个人所有。
- 参与者死亡后，共享物品栏清空；其他队友仍然活着。死亡者的个人装备按原版规则处理。死亡时，全队暂存在鼠标、工作台或其他临时菜单输入格里的物品也会被清空，以免借此保留共有物品；箱子等持久容器不受影响。
- 初次加入时如果个人背包尚有物品，会暂缓加入而不会删除这些物品。把它们存入箱子、退出菜单即可自动加入共享物品栏；不同存档各自独立。
- 此玩法故意存在物资损失风险，不建议在长期存档测试，也不要将模组安装到不知情的联机服务器。

## English quick start

Shared Fate is a server-side Fabric challenge mod for Minecraft Java 26.3 (Java 25). It is disabled by default. Install the JAR and a compatible Fabric API on the hosting client or dedicated server. Use a fresh challenge world. Players do not need this particular mod on their clients.

Empty personal backpacks and close all menus before an administrator runs `/sharedfate enable`. Late joiners with non-empty personal backpacks will be prompted to empty them before automatically joining. Survival and adventure participants share 36 backpack/hotbar slots. Health, hunger, armor, offhand, and ender chests stay personal. A participant's death clears the shared inventory without killing the other players. Temporary carried and crafting/menu inputs are cleared on death; persistent containers such as chests remain unaffected.

Use `/sharedfate status` to inspect the challenge, and empty the shared inventory before `/sharedfate disable`. Back up your worlds and disable the challenge before uninstalling the mod.



## 从源码构建 / Build from source

使用 JDK 25，将 `JAVA_HOME` 和命令行 Java 指向 JDK 25。Gradle Wrapper 固定为 9.8.2；首次构建需要访问 Gradle 和 Fabric 的官方依赖仓库。

Windows: `gradlew.bat build`  
Linux/macOS: `./gradlew build` （若脚本没有执行权限，先运行 `chmod +x gradlew`）。

Output: `build/libs/shared-fate-1.0.0.jar` (do not install the sources JAR).

The mod was built against Fabric API 0.169.4+26.3. The original isolated server tests used Minecraft 26.3 and Fabric Loader 0.19.5. A real two-computer LAN client session has not yet been independently tested. Compatibility with other Minecraft versions and inventory-altering mods is not guaranteed.

## 支持 / Support

See CONTRIBUTING.md for reproducible bug reports. This is an unofficial project.
