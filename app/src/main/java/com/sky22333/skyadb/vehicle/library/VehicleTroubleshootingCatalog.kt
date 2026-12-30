package com.sky22333.skyadb.vehicle.library

import com.sky22333.skyadb.vehicle.VehicleError
import com.sky22333.skyadb.vehicle.VehicleQuery
import com.sky22333.skyadb.vehicle.VehicleReadPhase
import com.sky22333.skyadb.vehicle.VehicleReadState
import com.sky22333.skyadb.vehicle.VehicleSnapshot

/**
 * Standard offline troubleshooting scenarios required across all vehicles,
 * aligned with CarADB's existing UsbStage and VehicleError classifications.
 */
object VehicleTroubleshootingCatalog {
    val standardItems: List<VehicleTroubleshootItem> = listOf(
        VehicleTroubleshootItem(
            id = "charge_only",
            title = "仅充电不传输数据",
            symptom = "插线后手机/平板只显示充电图标，CarADB 首页 USB 列表无任何设备变化。",
            firstChecks = listOf(
                "确认接入的是车机标注数据传输/互联图标的主 USB 数据口，而非后排或扶手箱纯充电口。",
                "检查线材是否为支持数据传输的线缆（部分充电线缺少 D+/D- 数据线芯）。",
                "核对是否额外串联了不兼容的 OTG 转接头或集线器（CA-0002 实车曾出现特定 OTG 转接组合仅充电）。",
            ),
            nextSteps = listOf(
                "更换一根确认可传输数据的 USB 线或直接用普通 U 盘验证该接口是否能被车机读取。",
                "检查手机系统设置中的「OTG 连接」开关是否已开启（部分品牌手机闲置 10 分钟后自动关闭）。",
            ),
            stopConditions = "切勿强行将两个主动对外供电的 USB 主机接口直连；更换线材与接口后仍无数据反应时停止排查。",
            errorCategory = "UsbStage.Discovery",
        ),
        VehicleTroubleshootItem(
            id = "usb_not_detected",
            title = "未识别 USB 设备",
            symptom = "CarADB 点击刷新后仍提示未检测到 USB 设备，系统也未弹出 USB 权限询问。",
            firstChecks = listOf(
                "确认手机/平板本身支持 USB Host（OTG）功能且系统 OTG 开关处于开启状态。",
                "确认车机处于上电启动完成状态，非休眠、黑屏或熄火断电状态。",
                "检查物理接口是否松动或插槽空间过窄导致插头未插到底。",
            ),
            nextSteps = listOf(
                "断开线缆后先插车机侧再接手机/平板侧，返回 CarADB 首页点击刷新按钮重新枚举。",
                "关闭手机上其他占用 USB 的工具软件（如其他 ADB 客户端或文件传输应用）。",
            ),
            stopConditions = "多次插拔并在另一台设备确认线材正常后车机仍无 USB 枚举响应，说明该接口或固件可能未开放物理 USB 设备模式，停止反复插拔。",
            errorCategory = "UsbStage.Discovery",
        ),
        VehicleTroubleshootItem(
            id = "no_adb_interface",
            title = "识别到 USB 但无 ADB 接口",
            symptom = "手机识别到 USB 连接提示，但 CarADB 未发现可用的 USB ADB 接口（USB 接口类不匹配）。",
            firstChecks = listOf(
                "核对车机端是否已从 Host（主控/U 盘模式）切换为 Device（设备/调试模式）。",
                "确认车机「开发者选项 → USB 调试」或对应厂商授权调试开关已处于开启状态。",
                "确认车机当前未被 CarPlay / CarLife / HiCar 有线互联通道独占。",
            ),
            nextSteps = listOf(
                "按车型快速接入第 3–4 步复核 USB 模式与调试开关；部分车机需要关闭再重新打开调试开关以重新枚举 USB 端点。",
                "若档案注明该固件曾观察到重启后生效，仅在安全停车状态下按正常车机重启流程验证一次。",
            ),
            stopConditions = "若车机设置及授权维护界面中已无 ADB 或 Device 模式开关，说明当前固件已关闭该入口，切勿尝试未知工程项或拆机改线。",
            errorCategory = "UsbStage.Mode",
        ),
        VehicleTroubleshootItem(
            id = "dual_permissions",
            title = "手机 USB 权限与车机 ADB 授权失败",
            symptom = "首页提示「授权失败」、USB 权限被拒绝或握手超时。",
            firstChecks = listOf(
                "区分两阶段授权：先确认手机/平板弹出的「允许 CarADB 访问 USB 设备」系统权限，再查看车机屏幕是否弹出「允许 USB 调试」RSA 密钥确认框。",
                "检查手机后台是否有其他 ADB 应用正在抢占同一 USB 接口（会造成握手阻塞或超时）。",
            ),
            nextSteps = listOf(
                "如误点拒绝，拔下数据线重新插入并在 CarADB 首页点击连接重新触发授权。",
                "若车机屏幕未弹出授权框但握手超时，检查车机是否停留在倒车影像、休眠弹窗或全屏遮罩界面。",
            ),
            stopConditions = "Kadb 握手超时不能单独证明车机拒绝授权；严禁使用提权或绕过认证的工具，连续失败请导出脱敏日志排查。",
            errorCategory = "UsbStage.HostPermission / ADB_AUTHORIZING",
        ),
        VehicleTroubleshootItem(
            id = "connection_dropped",
            title = "连接中断或反复掉线",
            symptom = "已建立会话后页面提示「连接已断开」或刷新设备信息失败。",
            firstChecks = listOf(
                "检查数据线接口是否因晃动接触不良，或供电不足触发 USB 重置。",
                "检查车机是否因长时间未操作进入省电休眠，或手机息屏限制了后台网络/USB 活动。",
                "检查是否同时打开了多个 ADB 客户端导致会话被抢占。",
            ),
            nextSteps = listOf(
                "连接中断后旧的读取结果会自动失效，请先确认物理连接稳定，再返回 CarADB 首页手动重新连接。",
                "重连成功后重新执行一次只读采集，核对本次新会话的读取结果。",
            ),
            stopConditions = "行驶中严禁插拔线缆或重新连接；若反复断连并伴随车机卡顿或黑屏，立即断开数据线并观察原车功能恢复。",
            errorCategory = "ConnectionState.Offline / TrialEvent.LOST",
        ),
        VehicleTroubleshootItem(
            id = "readonly_query_failed",
            title = "只读查询部分失败或被拒绝",
            symptom = "ADB 会话已建立，但设备详情或本页显示部分字段为「权限不足 / 超时 / 不可用 / 解析异常」。",
            firstChecks = listOf(
                "核对失败项的错误类型：DENIED（系统策略限制）、TIMEOUT（单条查询超过 5 秒）、UNAVAILABLE（设备未提供该属性或节点）、INVALID（输出格式与预期不符）。",
                "确认成功读取项是否已涵盖车型身份与系统版本，部分受限字段（如 policy_control 或停用包列表）不影响基础只读诊断。",
            ),
            nextSteps = listOf(
                "点击刷新仅重试当前有效会话的只读查询；无需为此获取 Root 或修改系统权限。",
                "导出脱敏诊断日志，对照车型档案记录当前固件与受限项差异。",
            ),
            stopConditions = "遇到 DENIED 或 UNAVAILABLE 属于车机系统权限边界，禁止通过提权、su 或未知写入命令绕过。",
            errorCategory = "VehicleError.DENIED / TIMEOUT / UNAVAILABLE / INVALID",
        ),
        VehicleTroubleshootItem(
            id = "firmware_changed",
            title = "固件版本变更或 OTA 后入口失效",
            symptom = "车机系统版本高于档案标注范围，或 OTA 升级后原本可用的调试菜单、开关消失。",
            firstChecks = listOf(
                "在车机「设置 → 系统 → 关于」核对当前车机平台版本、主机固件号、MCU 版本及 Android 版本。",
                "核对当前车型代际与主机供应商（例如 2021 款哈弗 H6 国潮版 Android 8.1 与第三代 H6 Android 9 不可混用）。",
            ),
            nextSteps = listOf(
                "将实车最新版本号与现状记录到「实测记录」中（仅记录公开版本信息，勿录入 VIN 或密码）。",
                "如需厂商维护支持，请咨询品牌官方客服或授权 4S 服务点确认当前固件的合规诊断方式。",
            ),
            stopConditions = "固件版本不符或入口已关闭时立即停止套用旧教程，禁止降级刷机、篡改系统包或拆机短接。",
            errorCategory = "VersionApplicabilityStatus.OBSOLETE_OR_OTA_RESTRICTED",
        ),
        VehicleTroubleshootItem(
            id = "wireless_pairing_failed",
            title = "无线调试配对或连接失败",
            symptom = "输入车机 IP 与端口后无法配对或连接超时。",
            firstChecks = listOf(
                "确认手机与车机处于同一局域网，且手机热点或路由器未开启「AP 隔离 / 客户端隔离」。",
                "严格区分「配对端口」与「连接端口」：Android 11+ 无线调试每次生成的配对端口与连接端口不同，不可混淆；旧版网络 ADB 也不预设固定端口，应以车机实际显示端口为准。",
                "确认车机 Wi-Fi 频段兼容性（部分车机如安波福 403A 仅支持 2.4 GHz，不识别 5 GHz 热点）。",
            ),
            nextSteps = listOf(
                "在车机网络详情中重新核对当前实际 IP 地址，再前往 CarADB「无线配对」或「局域网发现」重试。",
                "如车机本身不支持无线调试，请优先改用已核实的 USB 数据口方式。",
            ),
            stopConditions = "切勿使用恢复出厂间隙抢连或 DNS 劫持等绕过手段开启无线端口；无法通过正常设置启用无线调试时停止尝试。",
            errorCategory = "DiagnosticModule.Pairing / WifiAdb",
        ),
    )

    fun mergedFor(profile: VehicleLibraryProfile): List<VehicleTroubleshootItem> {
        val customById = profile.troubleshootItems.associateBy { it.id }
        val base = standardItems.map { item -> customById[item.id] ?: item }
        val extras = profile.troubleshootItems.filter { it.id !in standardItems.mapTo(mutableSetOf()) { std -> std.id } }
        return extras + base
    }
}

/** Generic offline guidance when a vehicle is not yet in the library. */
object UnknownVehicleReadOnlyGuide {
    val steps: List<String> = listOf(
        "1. 车机端：保持车辆安全停放（挂 P 档、拉电子手刹）并取得车主授权，在「设置 → 系统 / 关于本机」记录车型年款、车机平台版本、Android 版本及固件号。",
        "2. 手机/平板端：确认设备支持 USB Host（OTG）并开启 OTG 开关，准备支持数据传输的 USB 线与适配转接头，优先通过普通 U 盘辨认车机数据口（避开纯充电口）。",
        "3. 车机端：仅在原厂设置中存在官方可见的「开发者选项 / USB 调试」或经厂商授权服务点确认的合规入口时开启调试；不猜测维护密码、不绕过访问限制、不拆机改线。",
        "4. 两端连接：接入数据口后在 CarADB 首页检查 USB 枚举，分别确认手机端 USB 权限与车机端 ADB 授权弹窗。",
        "5. 只读确认：连接成功后在 CarADB 查看只读设备信息并导出脱敏记录；结束后及时断开连接、关闭临时调试并核验原车功能正常。",
    )
    const val notice: String = "未收录车型不会套用其他车型的隐藏入口或口令；本帮助仅遵循 Android 官方标准 ADB 只读连接流程。"
}

/**
 * Evaluates live read-only telemetry strictly for the active session,
 * separating tutorial check progress from real device data.
 */
object SessionReadResultEvaluator {
    fun evaluate(
        activeSessionId: Long?,
        isConnected: Boolean,
        connectedDeviceLabel: String?,
        connectedIdentity: ConnectedDeviceIdentity?,
        snapshot: VehicleSnapshot?,
        selectedProfile: VehicleLibraryProfile?,
        allProfiles: List<VehicleLibraryProfile>,
        readState: VehicleReadState? = null,
    ): CurrentSessionReadStatus {
        if (!isConnected || activeSessionId == null) {
            return CurrentSessionReadStatus.Disconnected
        }
        val label = connectedDeviceLabel?.takeIf(String::isNotBlank) ?: "已连接设备"

        val matchingReadState = readState?.takeIf { it.sessionId == activeSessionId }
        if (matchingReadState != null) {
            val historical = matchingReadState.lastSuccessfulSnapshot
                ?.takeIf { it.sessionId == activeSessionId }
                ?.let { prev ->
                    toHistoricalSnapshot(
                        snapshot = prev,
                        capturedAtMillis = matchingReadState.lastSuccessfulAtMillis ?: prev.capturedAtMillis,
                    )
                }
            when (matchingReadState.phase) {
                VehicleReadPhase.REFRESHING -> return CurrentSessionReadStatus.Refreshing(
                    sessionId = activeSessionId,
                    deviceLabel = label,
                    previousSnapshot = historical,
                )
                VehicleReadPhase.FAILED -> return CurrentSessionReadStatus.RefreshFailed(
                    sessionId = activeSessionId,
                    deviceLabel = label,
                    failedAtMillis = matchingReadState.failedAtMillis,
                    reason = matchingReadState.failureReason,
                    previousSnapshot = historical,
                )
                VehicleReadPhase.READY -> {
                    val liveSnap = matchingReadState.latestSnapshot?.takeIf { it.sessionId == activeSessionId }
                        ?: return CurrentSessionReadStatus.WaitingForRead(
                            sessionId = activeSessionId,
                            deviceLabel = label,
                        )
                    return buildAvailable(
                        activeSessionId = activeSessionId,
                        label = label,
                        connectedIdentity = connectedIdentity,
                        snapshot = liveSnap,
                        selectedProfile = selectedProfile,
                        allProfiles = allProfiles,
                    )
                }
                VehicleReadPhase.IDLE -> {
                    // Fall through: wait for live read unless a test fake only populated currentVehicleSnapshot.
                }
            }
        }

        // Reject missing snapshots OR snapshots from any previous session (prevents stale cache carry-over).
        if (snapshot == null || snapshot.sessionId != activeSessionId) {
            return CurrentSessionReadStatus.WaitingForRead(
                sessionId = activeSessionId,
                deviceLabel = label,
            )
        }
        return buildAvailable(
            activeSessionId = activeSessionId,
            label = label,
            connectedIdentity = connectedIdentity,
            snapshot = snapshot,
            selectedProfile = selectedProfile,
            allProfiles = allProfiles,
        )
    }

    private fun extractFields(snapshot: VehicleSnapshot): Pair<List<SessionReadFieldItem>, List<SessionReadFailedItem>> {
        val succeeded = buildList {
            val identityParts = listOfNotNull(snapshot.manufacturer, snapshot.model, snapshot.device)
            if (identityParts.isNotEmpty()) {
                add(SessionReadFieldItem("设备标识", identityParts.joinToString(" / ")))
            }
            if (!snapshot.androidVersion.isNullOrBlank() || snapshot.sdk != null) {
                val ver = buildString {
                    append(snapshot.androidVersion ?: "--")
                    snapshot.sdk?.let { append(" / SDK $it") }
                }
                add(SessionReadFieldItem("Android / SDK", ver))
            }
            snapshot.abiList?.let { add(SessionReadFieldItem("ABI", it)) }
            snapshot.boardPlatform?.let { add(SessionReadFieldItem("主板平台", it)) }
            snapshot.hardware?.let { add(SessionReadFieldItem("硬件名", it)) }
            snapshot.presentCores?.let { add(SessionReadFieldItem("CPU 核心", "$it 核")) }
            if (!snapshot.memoryTotal.isNullOrBlank() || !snapshot.memoryAvailable.isNullOrBlank()) {
                val mem = listOfNotNull(
                    snapshot.memoryTotal?.let { "总 $it" },
                    snapshot.memoryAvailable?.let { "可用 $it" },
                ).joinToString(" · ")
                add(SessionReadFieldItem("内存", mem))
            }
            snapshot.storage?.let { st ->
                val gib = String.format(java.util.Locale.US, "%.2f GiB", st.totalKiB / 1048576.0)
                add(SessionReadFieldItem("/data 分区", "${st.totalKiB} KiB（约 $gib）"))
            }
            snapshot.physicalSize?.let { phys ->
                val sizeText = buildString {
                    append(phys)
                    snapshot.overrideSize?.let { append("（覆盖 $it）") }
                    snapshot.physicalDensity?.let { append(" · $it dpi") }
                }
                add(SessionReadFieldItem("显示参数", sizeText))
            }
            snapshot.currentUser?.let { add(SessionReadFieldItem("当前用户", "user $it")) }
            snapshot.disabledPackageCount?.let { add(SessionReadFieldItem("停用应用数", "$it 个")) }
            snapshot.policyControl?.let { add(SessionReadFieldItem("policy_control", it)) }
        }
        val failed = snapshot.errors.entries.map { (query, error) ->
            SessionReadFailedItem(
                query = query,
                label = queryDisplayName(query),
                error = error,
            )
        }
        return succeeded to failed
    }

    private fun resolveOutcome(
        succeeded: List<SessionReadFieldItem>,
        failed: List<SessionReadFailedItem>,
    ): SessionReadOutcome = when {
        succeeded.isEmpty() -> SessionReadOutcome.FAILED
        failed.isEmpty() -> SessionReadOutcome.SUCCESS
        else -> SessionReadOutcome.PARTIAL
    }

    private fun toHistoricalSnapshot(
        snapshot: VehicleSnapshot,
        capturedAtMillis: Long,
    ): HistoricalReadSnapshot {
        val (succeeded, failed) = extractFields(snapshot)
        return HistoricalReadSnapshot(
            snapshot = snapshot,
            capturedAtMillis = capturedAtMillis,
            outcome = resolveOutcome(succeeded, failed),
            succeededFields = succeeded,
            failedFields = failed,
        )
    }

    private fun buildAvailable(
        activeSessionId: Long,
        label: String,
        connectedIdentity: ConnectedDeviceIdentity?,
        snapshot: VehicleSnapshot,
        selectedProfile: VehicleLibraryProfile?,
        allProfiles: List<VehicleLibraryProfile>,
    ): CurrentSessionReadStatus.Available {
        val (succeeded, failed) = extractFields(snapshot)
        val outcome = resolveOutcome(succeeded, failed)

        val effectiveIdentity = ConnectedDeviceIdentity(
            brand = connectedIdentity?.brand,
            manufacturer = snapshot.manufacturer ?: connectedIdentity?.manufacturer,
            model = snapshot.model ?: connectedIdentity?.model,
            device = snapshot.device ?: connectedIdentity?.device,
            androidRelease = snapshot.androidVersion ?: connectedIdentity?.androidRelease,
            sdk = snapshot.sdk ?: connectedIdentity?.sdk,
        )
        val relation = resolveProfileRelation(effectiveIdentity, selectedProfile, allProfiles)

        return CurrentSessionReadStatus.Available(
            sessionId = activeSessionId,
            deviceLabel = label,
            outcome = outcome,
            relationToSelectedProfile = relation,
            succeededFields = succeeded,
            failedFields = failed,
            snapshot = snapshot,
        )
    }

    private fun resolveProfileRelation(
        identity: ConnectedDeviceIdentity,
        selectedProfile: VehicleLibraryProfile?,
        allProfiles: List<VehicleLibraryProfile>,
    ): SessionProfileRelation {
        if (selectedProfile == null) return SessionProfileRelation.DIFFERENT_OR_UNKNOWN_DEVICE
        val match = VehicleLibraryMatcher.match(identity, allProfiles)
        return when (match) {
            is VehicleMatchResult.Matched -> when {
                match.candidate.profile.id != selectedProfile.id -> SessionProfileRelation.DIFFERENT_OR_UNKNOWN_DEVICE
                match.candidate.kind == VehicleMatchKind.EXACT -> SessionProfileRelation.EXACT_MATCH
                else -> SessionProfileRelation.FIRMWARE_UNVERIFIED_MATCH
            }
            is VehicleMatchResult.PossibleMatches -> {
                if (match.candidates.any { it.profile.id == selectedProfile.id }) {
                    SessionProfileRelation.POSSIBLE_MATCH
                } else {
                    SessionProfileRelation.DIFFERENT_OR_UNKNOWN_DEVICE
                }
            }
            VehicleMatchResult.Disconnected, VehicleMatchResult.UnknownDevice ->
                SessionProfileRelation.DIFFERENT_OR_UNKNOWN_DEVICE
        }
    }

    private fun queryDisplayName(query: VehicleQuery): String = when (query) {
        VehicleQuery.MANUFACTURER -> "厂商标识"
        VehicleQuery.MODEL -> "设备型号"
        VehicleQuery.DEVICE -> "设备代号"
        VehicleQuery.ANDROID_VERSION -> "Android 版本"
        VehicleQuery.SDK -> "SDK 级别"
        VehicleQuery.ABI_LIST -> "ABI 架构"
        VehicleQuery.BOARD_PLATFORM -> "主板平台"
        VehicleQuery.HARDWARE -> "硬件平台"
        VehicleQuery.CPU_PRESENT -> "CPU 核心"
        VehicleQuery.MEMORY -> "内存信息"
        VehicleQuery.STORAGE -> "/data 分区存储"
        VehicleQuery.SIZE -> "屏幕分辨率"
        VehicleQuery.DENSITY -> "屏幕密度 DPI"
        VehicleQuery.CURRENT_USER -> "当前用户"
        VehicleQuery.DISABLED_PACKAGES -> "停用应用数"
        VehicleQuery.POLICY_CONTROL -> "显示策略 policy_control"
    }
}
