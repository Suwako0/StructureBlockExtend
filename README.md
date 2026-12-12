# Structure Block Extend

Minecraft **1.21.1** · **NeoForge 21.1.249** · Java 21 · 服务端 + 客户端都要装

让原版**结构方块**可以保存 / 加载尺寸超过 `48×48×48` 的结构。

原版在结构方块的三个位置写死了 48：网络包编码（真正的硬闸口）、方块实体 NBT 读取、客户端界面发包。
本模组逐个拆掉，**结构模板本身（`StructureTemplate`）没有任何尺寸上限**，所以拆完之后保存与加载都按玩家填写的尺寸工作。

---

## 1. 安装

| 位置 | 是否需要 | 说明 |
|---|---|---|
| 服务端（专用服 / 单人整合） | **必须** | 尺寸钳制与保存 / 加载都在服务端执行 |
| 客户端 | **需要**（才能输入 >48） | 界面里填大数字要走自定义载荷；只有原版客户端时仍保持原版 48 限制 |

把 `build/libs/structureblockextend-1.0.0.jar` 丢进 `mods/`（客户端与服务端各一份）。

## 2. 使用

1. `/give @s structure_block`，放下结构方块，切到 **SAVE**。
2. 在 `SIZE` 的 X / Y / Z 里直接填大于 48 的数字（例如 `300 200 96`），点 **DONE** / **SAVE**。
3. 保存成功后模板写入存档的 `generated/structureblockextend/<名字>.nbt`（与原版同一位置）。
4. 切到 **LOAD**，同一名字点 **LOAD** 即可按原尺寸放回。

行为与原版一致的部分：成功 / 失败提示、`DETECT`（结构角落探测）、`INCLUDE ENTITIES`、`SHOW AIR`、
完整性 / 种子、镜像与旋转、`结构方块` 需要创造模式与 OP 权限（`canUseGameMasterBlocks`）。

服务端若把尺寸钳小了，会在聊天栏提示实际应用的值。

## 3. 配置

`config/structureblockextend-common.toml`（COMMON，服务端为准；两端各自读自己的文件）：

```toml
maxSizePerAxis = 256      # 单轴最大结构尺寸，原版 48，范围 48..4096
maxOffsetPerAxis = 512    # posX/posY/posZ 允许的最大绝对值，原版 48，范围 48..30000000
```

> 保存 / 加载的耗时与结构体积成正比：`N³` 增长。4096³ 在现实中会把服务器卡死，按需调高即可。

## 4. 原理：三处 48 闸口

| # | 位置 | 原版行为 | 本模组做法 |
|---|---|---|---|
| 1 | `ServerboundSetStructureBlockPacket` 读写 | `writeByte` 写 size/offset，读回时 `Mth.clamp(..., 0, 48)` / `±48` | 超出原版可无损编码范围时，客户端改发自定义载荷 `StructureBlockPayload`；服务端收到后按配置钳制，再构造一个**原版包对象**并交给原版 `handleSetStructureBlock`。范围内仍走原版包，线上字节完全一致 |
| 2 | `StructureBlockEntity#loadAdditional` | `posX/Y/Z` 钳到 `±48`，`sizeX/Y/Z` 钳到 `0..48` | Mixin 按出现顺序重定向 6 次 `Mth.clamp`，边界换成 `±30,000,000` / `0..65536`（见 `StructureBlockLimits`）。不整体覆盖方法，升级风险最小 |
| 3 | `StructureBlockEditScreen#sendToServer` | 直接把界面数字塞进原版包 | Mixin 重定向 `ClientPacketListener.send` 调用：数值越界且服务端协商到本模组通道时改发自定义载荷，否则原样转发 |

设计要点：

- **不修改原版包的线上格式**：未越界时与原版逐字节一致，服务器上其他玩家的原版行为不受影响。
- **载荷用 `optional` 注册**：只装了客户端的玩家连原版 / 未装本模组的服务器不会被踢，只是能力退化为原版 48。
- **NBT 钳制边界固定、不读配置**：避免客户端与服务端配置不一致时，服务端同步下来的大尺寸被客户端再次压小（GUI 显示与实际保存对不上）。
- **复用原版 handler**：保存 / 加载 / 探测 / 应用数据、权限判定、聊天栏提示、方块同步全部走原版代码，没有第二套实现。

## 5. 已知边界

- `DETECT`（结构角落探测）仍受原版 **±80 格扫描范围**限制：能探测到尺寸 >48 的结构（80 以内），但探测不到跨度超过 80 的。
  这是探测扫描范围，与保存 / 加载上限无关。
- 超大结构的保存 / 加载是同步执行的，会随体积线性到立方级占用服务器主线程；请按配置自行控制。
- 只有装了本模组的客户端才能输入 >48 的尺寸（原版客户端界面仍会按 48 处理）。

## 6. 构建

```bat
gradlew.bat build
```

产物：`build/libs/structureblockextend-1.0.0.jar`。
首次构建由 NeoForm 反编译 Minecraft，可能需要较长时间；之后增量构建为秒级。

开发运行：`gradlew.bat runClient` / `gradlew.bat runServer`。

## 7. 验证记录（本机实测）

- `gradlew.bat build` 通过（NeoForge 21.1.249 / MC 1.21.1 / Java 21）。
- 专用服务端无头自测（临时测试代码，验证后已删除）：
  - NBT 反向读取 `size=300,200,128 / pos=100,-75,120` 原样保留 → **PASS**（第 2 处闸口生效）。
  - 自定义载荷编解码往返一致；`needsExtendedPath(48×48×48)=false`、`needsExtendedPath(96×3×96)=true` → **PASS**。
  - 真实路径：结构方块 `size=96×3×96` → `saveStructure()` 成功 → 模板尺寸正确 → 清空标记方块 → `placeStructure()` 还原成功 → **PASS**（原版保存 / 加载链路对 >48 无阻碍）。
- 开发客户端：强制加载 `StructureBlockEditScreen` 无 Mixin 错误；导出织入后的类并 `javap` 确认
  `redirect$...$sbe$sendExtendedStructurePacket` 已并入目标方法，且调用 `StructureBlockPayload.needsExtendedPath / TYPE / hasChannel / from` → **PASS**（第 3 处闸口生效）。
