package com.example.cs2lineuptrainer.data

import com.example.cs2lineuptrainer.R
import com.example.cs2lineuptrainer.domain.Lineup
import com.example.cs2lineuptrainer.domain.MapInfo
import com.example.cs2lineuptrainer.domain.RadarCalibration

// Официальные значения радара de_mirage (pos_x, pos_y, scale). Проверены по точкам, отмеченным на радаре вручную:
// расхождение около 2 px из 343, то есть меньше 1 %.
val MirageCalibration = RadarCalibration(posX = -3230f, posY = 1713f, scale = 5f)

// Данные по Mirage. Лайнапы создаёт скрипт tools/convert_lineups.py (результат лежит в MirageGenerated.kt).
object MirageData {
    const val MAP_ID = "mirage"

    val map = MapInfo(id = MAP_ID, name = "Mirage", radar = R.drawable.mirage_radar, calibration = MirageCalibration)

    val lineups: List<Lineup> = MirageGenerated.lineups
}
