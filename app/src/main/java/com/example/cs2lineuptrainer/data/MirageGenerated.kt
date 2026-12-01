package com.example.cs2lineuptrainer.data

import com.example.cs2lineuptrainer.R
import com.example.cs2lineuptrainer.domain.Area
import com.example.cs2lineuptrainer.domain.GrenadeType
import com.example.cs2lineuptrainer.domain.Lineup
import com.example.cs2lineuptrainer.domain.LineupMedia
import com.example.cs2lineuptrainer.domain.MouseButtons
import com.example.cs2lineuptrainer.domain.Movement
import com.example.cs2lineuptrainer.domain.Offset01
import com.example.cs2lineuptrainer.domain.Side
import com.example.cs2lineuptrainer.domain.ThrowModifier
import com.example.cs2lineuptrainer.domain.ThrowType

// Этот файл создаёт скрипт tools/convert_lineups.py. Вручную не править.
object MirageGenerated {
    // Каждая точка описана один раз, лайнапы ссылаются на неё.
    private val p_t_spawn_2 = mapPoint(MirageCalibration, "t_spawn_2", "T spawn 2", 1296.0f, 32.0f)
    private val p_window = mapPoint(MirageCalibration, "window", "Window", -1165.864258f, -630.737915f)
    private val p_t_spawn_4 = mapPoint(MirageCalibration, "t_spawn_4", "T spawn 4", 1216.0f, -115.0f)
    private val p_t_spawn_5 = mapPoint(MirageCalibration, "t_spawn_5", "T spawn 5", 1216.0f, -16.0f)
    private val p_t_spawn_8 = mapPoint(MirageCalibration, "t_spawn_8", "T spawn 8", 1216.0f, -211.0f)
    private val p_t_spawn_9 = mapPoint(MirageCalibration, "t_spawn_9", "T spawn 9", 1216.0f, -307.0f)
    private val p_t_spawn_10 = mapPoint(MirageCalibration, "t_spawn_10", "T spawn 10", 1216.0f, -307.0f)
    private val p_aps_smoke_corner = mapPoint(MirageCalibration, "aps_smoke_corner", "aps corner", -160.049744f, 887.940796f)
    private val p_kitchen = mapPoint(MirageCalibration, "kitchen", "kitchen", -1921.965332f, -251.939331f)

    val lineups: List<Lineup> = listOf(
        Lineup(
            id = "mirage_smoke_insta_window_2",
            mapId = MirageData.MAP_ID,
            grenade = GrenadeType.SMOKE,
            side = Side.T,
            area = Area.MID,
            title = "Инста смок в окно со второго спавна",
            target = p_window,
            origin = p_t_spawn_2,
            standView = LineupMedia.Image(R.drawable.gen_mirage_smoke_insta_window_2_stand),
            aimPoint = Offset01(0.5f, 0.5f),
            throwType = ThrowType(
                modifier = ThrowModifier.SHIFT,
                movement = Movement.FORWARD_STEP,
                jump = true,
                buttons = MouseButtons.LMB,
            ),
            howTo = LineupMedia.Image(R.drawable.gen_mirage_smoke_insta_window_2_howto),
            description = "ориентируйтесь на угол, бросайте в прыжке с шифтом и маленьким подшагом",
        ),
        Lineup(
            id = "mirage_smoke_insta_window_4",
            mapId = MirageData.MAP_ID,
            grenade = GrenadeType.SMOKE,
            side = Side.T,
            area = Area.MID,
            title = "Инста смок в окно с четвертого спавна",
            target = p_window,
            origin = p_t_spawn_4,
            standView = LineupMedia.Image(R.drawable.gen_mirage_smoke_insta_window_4_stand),
            aimPoint = Offset01(0.5f, 0.5f),
            throwType = ThrowType(
                modifier = ThrowModifier.SHIFT,
                movement = Movement.FORWARD_STEP,
                jump = true,
                buttons = MouseButtons.LMB,
            ),
            howTo = LineupMedia.Image(R.drawable.gen_mirage_smoke_insta_window_4_howto),
            description = "ориентируйтесь на точки на ковре, бросайте в прыжке с шифтом и маленьким подшагом",
        ),
        Lineup(
            id = "mirage_smoke_insta_window_5",
            mapId = MirageData.MAP_ID,
            grenade = GrenadeType.SMOKE,
            side = Side.T,
            area = Area.MID,
            title = "Инста смок в окно с пятого спавна",
            target = p_window,
            origin = p_t_spawn_5,
            standView = LineupMedia.Image(R.drawable.gen_mirage_smoke_insta_window_5_stand),
            aimPoint = Offset01(0.5f, 0.5f),
            throwType = ThrowType(
                modifier = ThrowModifier.SHIFT,
                movement = Movement.FORWARD_STEP,
                jump = true,
                buttons = MouseButtons.LMB,
            ),
            howTo = LineupMedia.Image(R.drawable.gen_mirage_smoke_insta_window_5_howto),
            description = "ориентируйтесь на нижний край бортика и дверной косяк, бросайте в прыжке с шифтом и маленьким подшагом",
        ),
        Lineup(
            id = "mirage_smoke_insta_window_8",
            mapId = MirageData.MAP_ID,
            grenade = GrenadeType.SMOKE,
            side = Side.T,
            area = Area.MID,
            title = "Инста смок в окно с восьмого спавна",
            target = p_window,
            origin = p_t_spawn_8,
            standView = LineupMedia.Image(R.drawable.gen_mirage_smoke_insta_window_8_stand),
            aimPoint = Offset01(0.5f, 0.5f),
            throwType = ThrowType(
                modifier = ThrowModifier.SHIFT,
                movement = Movement.FORWARD_STEP,
                jump = true,
                buttons = MouseButtons.LMB,
            ),
            howTo = LineupMedia.Image(R.drawable.gen_mirage_smoke_insta_window_8_howto),
            description = "ориентируйтесь на рог перил слева от белого пятна, бросайте в прыжке с шифтом и маленьким подшагом",
        ),
        Lineup(
            id = "mirage_smoke_insta_window_9",
            mapId = MirageData.MAP_ID,
            grenade = GrenadeType.SMOKE,
            side = Side.T,
            area = Area.MID,
            title = "Инста смок в окно с девятого спавна",
            target = p_window,
            origin = p_t_spawn_9,
            standView = LineupMedia.Image(R.drawable.gen_mirage_smoke_insta_window_9_stand),
            aimPoint = Offset01(0.5f, 0.5f),
            throwType = ThrowType(
                modifier = ThrowModifier.SHIFT,
                movement = Movement.FORWARD_STEP,
                jump = true,
                buttons = MouseButtons.LMB,
            ),
            howTo = LineupMedia.Image(R.drawable.gen_mirage_smoke_insta_window_9_howto),
            description = "ориентируйтесь на пятна, отойдите ровно в право пока прицел не дойдет до орандевой стены, бросайте в прыжке с шифтом и маленьким подшагом",
        ),
        Lineup(
            id = "mirage_smoke_insta_window_10",
            mapId = MirageData.MAP_ID,
            grenade = GrenadeType.SMOKE,
            side = Side.T,
            area = Area.MID,
            title = "Инста смок в окно с десятого спавна",
            target = p_window,
            origin = p_t_spawn_10,
            standView = LineupMedia.Image(R.drawable.gen_mirage_smoke_insta_window_10_stand),
            aimPoint = Offset01(0.5f, 0.5f),
            throwType = ThrowType(
                modifier = ThrowModifier.SHIFT,
                movement = Movement.FORWARD_STEP,
                jump = true,
                buttons = MouseButtons.LMB,
            ),
            howTo = LineupMedia.Image(R.drawable.gen_mirage_smoke_insta_window_10_howto),
            description = "ориентируйтесь чуть выше пятна, бросайте в прыжке с шифтом и маленьким подшагом",
        ),
        Lineup(
            id = "mirage_smoke_aps_kitchen",
            mapId = MirageData.MAP_ID,
            grenade = GrenadeType.SMOKE,
            side = Side.T,
            area = Area.B,
            title = "смок на китчен с апартаментов",
            target = p_kitchen,
            origin = p_aps_smoke_corner,
            standView = LineupMedia.Image(R.drawable.gen_mirage_smoke_aps_kitchen_stand),
            aimPoint = Offset01(0.5f, 0.5f),
            throwType = ThrowType(
                modifier = ThrowModifier.NONE,
                movement = Movement.STAND,
                jump = true,
                buttons = MouseButtons.LMB,
            ),
            howTo = LineupMedia.Image(R.drawable.gen_mirage_smoke_aps_kitchen_howto),
            description = "прицел на угол башни, бросок с прыжка",
        ),
    )
}
