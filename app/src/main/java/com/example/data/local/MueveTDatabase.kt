package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.data.model.CapacityLevel
import com.example.data.model.MapPoint
import com.example.data.model.TransitRoute
import com.example.data.model.TransitStop
import com.example.data.model.TransportType

@Database(
    entities = [TransitRouteEntity::class, RouteReportEntity::class],
    version = 1,
    exportSchema = false,
)
@TypeConverters(TransitConverters::class)
abstract class MueveTDatabase : RoomDatabase() {
    abstract fun mueveTDao(): MueveTDao

    companion object {
        @Volatile
        private var INSTANCE: MueveTDatabase? = null

        fun getInstance(context: Context): MueveTDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MueveTDatabase::class.java,
                    "muevet_transit.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}

object SeedTransitCatalog {
    fun initialRoutes(): List<TransitRoute> {
        val now = System.currentTimeMillis()
        return listOf(
            TransitRoute(
                id = "ruta_76",
                code = "76",
                title = "Centro · Chapultepec",
                origin = "Centro",
                destination = "Chapultepec",
                transportType = TransportType.CAMION,
                transferInfo = "Sin transbordos",
                frequencyMinutes = 8,
                durationMinutes = 24,
                priceMxn = 10.0,
                capacity = CapacityLevel.HAY_LUGAR,
                stops = listOf(
                    TransitStop("s76_1", "Buenavista", 0.72f, 0.14f, 19.4465, -99.1528),
                    TransitStop("s76_2", "Juárez", 0.62f, 0.28f, 19.4352, -99.1588),
                    TransitStop("s76_3", "Paseo de la Reforma", 0.58f, 0.45f, 19.4270, -99.1620),
                    TransitStop("s76_4", "Insurgentes", 0.42f, 0.52f, 19.4235, -99.1672),
                    TransitStop("s76_5", "Sevilla", 0.30f, 0.65f, 19.4212, -99.1710),
                    TransitStop("s76_6", "Chapultepec", 0.22f, 0.85f, 19.4202, -99.1763),
                ),
                pathPoints = listOf(
                    MapPoint(0.79f, 0.02f, 19.449, -99.148),
                    MapPoint(0.72f, 0.14f, 19.4465, -99.1528),
                    MapPoint(0.62f, 0.28f, 19.4352, -99.1588),
                    MapPoint(0.58f, 0.45f, 19.4270, -99.1620),
                    MapPoint(0.42f, 0.52f, 19.4235, -99.1672),
                    MapPoint(0.30f, 0.65f, 19.4212, -99.1710),
                    MapPoint(0.22f, 0.85f, 19.4202, -99.1763),
                ),
                badgeColorHex = 0xFFEB6E3E,
                isDashed = false,
                highlightTag = "La más rápida",
                isSaved = true,
                lastTraveledAt = now - 3_600_000L * 4,
                distanceMeters = 280,
                reportCount = 14,
                lastUpdatedAt = now - 180_000L,
            ),
            TransitRoute(
                id = "ruta_76_12",
                code = "76 + 12",
                title = "Centro · Roma · Chapultepec",
                origin = "Centro",
                destination = "Chapultepec",
                transportType = TransportType.COMBI_CAMION,
                transferInfo = "1 transbordo",
                frequencyMinutes = 6,
                durationMinutes = 29,
                priceMxn = 14.0,
                capacity = CapacityLevel.CASI_LLENA,
                stops = listOf(
                    TransitStop("s7612_1", "Centro Histórico", 0.84f, 0.20f, 19.4338, -99.1400),
                    TransitStop("s7612_2", "Cuauhtémoc", 0.68f, 0.54f, 19.4256, -99.1544),
                    TransitStop("s7612_3", "Roma Norte", 0.55f, 0.78f, 19.4182, -99.1610),
                    TransitStop("s7612_4", "Durango", 0.36f, 0.74f, 19.4208, -99.1705),
                    TransitStop("s7612_5", "Chapultepec", 0.26f, 0.64f, 19.4202, -99.1763),
                ),
                pathPoints = listOf(
                    MapPoint(0.84f, 0.20f, 19.4338, -99.1400),
                    MapPoint(0.75f, 0.88f, 19.4125, -99.1480),
                    MapPoint(0.55f, 0.78f, 19.4182, -99.1610),
                    MapPoint(0.36f, 0.74f, 19.4208, -99.1705),
                    MapPoint(0.28f, 0.60f, 19.4202, -99.1763),
                ),
                badgeColorHex = 0xFF8B6BB1,
                isDashed = true,
                highlightTag = "Menos caminata",
                isSaved = false,
                lastTraveledAt = now - 86_400_000L,
                distanceMeters = 390,
                reportCount = 9,
                lastUpdatedAt = now - 600_000L,
            ),
            TransitRoute(
                id = "ruta_24",
                code = "24",
                title = "Buenavista · Insurgentes · Condesa",
                origin = "Buenavista",
                destination = "Condesa",
                transportType = TransportType.CAMION,
                transferInfo = "Sin transbordos",
                frequencyMinutes = 10,
                durationMinutes = 31,
                priceMxn = 8.0,
                capacity = CapacityLevel.HAY_LUGAR,
                stops = listOf(
                    TransitStop("s24_1", "Buenavista", 0.45f, 0.08f, 19.4465, -99.1528),
                    TransitStop("s24_2", "Reforma · Insurgentes", 0.51f, 0.44f, 19.4320, -99.1580),
                    TransitStop("s24_3", "Av. de los Insurgentes", 0.45f, 0.68f, 19.4235, -99.1645),
                    TransitStop("s24_4", "Álvaro Obregón", 0.54f, 0.84f, 19.4165, -99.1622),
                    TransitStop("s24_5", "Condesa", 0.60f, 0.94f, 19.4110, -99.1718),
                ),
                pathPoints = listOf(
                    MapPoint(0.45f, 0.02f, 19.449, -99.156),
                    MapPoint(0.51f, 0.44f, 19.4320, -99.1580),
                    MapPoint(0.45f, 0.68f, 19.4235, -99.1645),
                    MapPoint(0.54f, 0.84f, 19.4165, -99.1622),
                    MapPoint(0.60f, 0.96f, 19.4110, -99.1718),
                ),
                badgeColorHex = 0xFF527D5A,
                isDashed = false,
                highlightTag = "Más económica",
                isSaved = false,
                lastTraveledAt = null,
                distanceMeters = 450,
                reportCount = 7,
                lastUpdatedAt = now - 900_000L,
            ),
            TransitRoute(
                id = "ruta_t09",
                code = "T-09",
                title = "Juárez · Reforma · Polanco",
                origin = "Juárez",
                destination = "Polanco",
                transportType = TransportType.TAXI_COLECTIVO,
                transferInfo = "Sin transbordos",
                frequencyMinutes = 5,
                durationMinutes = 19,
                priceMxn = 15.0,
                capacity = CapacityLevel.CASI_LLENA,
                stops = listOf(
                    TransitStop("st09_1", "Metro Juárez", 0.78f, 0.34f, 19.4332, -99.1477),
                    TransitStop("st09_2", "Ángel de la Independencia", 0.46f, 0.48f, 19.4270, -99.1676),
                    TransitStop("st09_3", "Diana Cazadora", 0.25f, 0.56f, 19.4249, -99.1763),
                    TransitStop("st09_4", "Polanco Masaryk", 0.10f, 0.40f, 19.4328, -99.1905),
                ),
                pathPoints = listOf(
                    MapPoint(0.88f, 0.30f, 19.434, -99.143),
                    MapPoint(0.78f, 0.34f, 19.4332, -99.1477),
                    MapPoint(0.46f, 0.48f, 19.4270, -99.1676),
                    MapPoint(0.25f, 0.56f, 19.4249, -99.1763),
                    MapPoint(0.08f, 0.40f, 19.4328, -99.1905),
                ),
                badgeColorHex = 0xFFD4942A,
                isDashed = false,
                highlightTag = null,
                isSaved = false,
                lastTraveledAt = now - 172_800_000L,
                distanceMeters = 500,
                reportCount = 11,
                lastUpdatedAt = now - 1_200_000L,
            ),
            TransitRoute(
                id = "ruta_m17",
                code = "M-17",
                title = "Centro · Roma · Coyoacán",
                origin = "Centro",
                destination = "Coyoacán",
                transportType = TransportType.TROLEBUS,
                transferInfo = "Sin transbordos",
                frequencyMinutes = 12,
                durationMinutes = 38,
                priceMxn = 7.5,
                capacity = CapacityLevel.VA_LLENA,
                stops = listOf(
                    TransitStop("sm17_1", "Salto del Agua", 0.86f, 0.42f, 19.4268, -99.1422),
                    TransitStop("sm17_2", "Niños Héroes", 0.72f, 0.62f, 19.4193, -99.1505),
                    TransitStop("sm17_3", "Hospital General", 0.65f, 0.80f, 19.4136, -99.1539),
                    TransitStop("sm17_4", "Coyoacán Centro", 0.62f, 0.95f, 19.3502, -99.1620),
                ),
                pathPoints = listOf(
                    MapPoint(0.86f, 0.42f, 19.4268, -99.1422),
                    MapPoint(0.72f, 0.62f, 19.4193, -99.1505),
                    MapPoint(0.65f, 0.80f, 19.4136, -99.1539),
                    MapPoint(0.62f, 0.96f, 19.3502, -99.1620),
                ),
                badgeColorHex = 0xFF3E6D8C,
                isDashed = false,
                highlightTag = null,
                isSaved = false,
                lastTraveledAt = null,
                distanceMeters = 620,
                reportCount = 5,
                lastUpdatedAt = now - 2_400_000L,
            ),
            TransitRoute(
                id = "ruta_c03",
                code = "C-03",
                title = "Roma Norte · Chapultepec",
                origin = "Roma Norte",
                destination = "Chapultepec",
                transportType = TransportType.COMBI,
                transferInfo = "Sin transbordos",
                frequencyMinutes = 4,
                durationMinutes = 16,
                priceMxn = 9.0,
                capacity = CapacityLevel.HAY_LUGAR,
                stops = listOf(
                    TransitStop("sc03_1", "Plaza Río de Janeiro", 0.64f, 0.74f, 19.4209, -99.1602),
                    TransitStop("sc03_2", "Fuente de Cibeles", 0.46f, 0.68f, 19.4202, -99.1665),
                    TransitStop("sc03_3", "Metro Chapultepec", 0.24f, 0.82f, 19.4202, -99.1763),
                ),
                pathPoints = listOf(
                    MapPoint(0.64f, 0.74f, 19.4209, -99.1602),
                    MapPoint(0.46f, 0.68f, 19.4202, -99.1665),
                    MapPoint(0.24f, 0.82f, 19.4202, -99.1763),
                ),
                badgeColorHex = 0xFF4A7C59,
                isDashed = false,
                highlightTag = "Recomendada",
                isSaved = false,
                lastTraveledAt = null,
                distanceMeters = 330,
                reportCount = 8,
                lastUpdatedAt = now - 450_000L,
            ),
        )
    }
}
