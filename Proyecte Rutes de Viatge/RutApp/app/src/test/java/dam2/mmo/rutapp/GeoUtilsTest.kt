package dam2.mmo.rutapp

import dam2.mmo.rutapp.domain.DateUtils
import dam2.mmo.rutapp.domain.GeoUtils
import dam2.mmo.rutapp.domain.WeatherRisk
import dam2.mmo.rutapp.model.HourlyWeather
import dam2.mmo.rutapp.model.RiskLevel
import dam2.mmo.rutapp.model.TrackPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests de la lógica pura (sin Android): se ejecutan con ./gradlew test. */
class GeoUtilsTest {

    @Test
    fun haversine_unGradoDeLatitudSonUnos111Km() {
        val d = GeoUtils.haversineKm(TrackPoint(42.0, 1.0), TrackPoint(43.0, 1.0))
        assertEquals(111.2, d, 0.5)
    }

    @Test
    fun sampleIndices_incluyeInicioFinYPuntoMasAlto() {
        // Track recto de ~11 km con la cima en el índice 30
        val track = (0..100).map { i -> TrackPoint(42.0 + i * 0.001, 1.0, ele = if (i == 30) 2900.0 else 1500.0) }
        val idx = GeoUtils.sampleIndices(track, GeoUtils.cumulativeKm(track))
        assertTrue(0 in idx && 100 in idx && 30 in idx)
        assertTrue(idx.size <= 8)
        assertEquals(idx.sorted(), idx)   // ordenados por distancia
    }

    @Test
    fun mercator_idaYVueltaDevuelveLasMismasCoordenadas() {
        val x = GeoUtils.lonToMercatorX(2.153)
        val y = GeoUtils.latToMercatorY(42.397)
        assertEquals(2.153, GeoUtils.mercatorXToLon(x), 1e-9)
        assertEquals(42.397, GeoUtils.mercatorYToLat(y), 1e-9)
        assertEquals(5_220_640.0, y, 500.0)   // valor de referencia aproximado para Núria
    }

    @Test
    fun riesgo_rachasFuertesEsAlto() {
        val hours = listOf(HourlyWeather(time = "2026-11-24T12:00", windGusts = 85.0))
        assertEquals(RiskLevel.ALTO, WeatherRisk.evaluate(hours, 2000.0))
    }

    @Test
    fun riesgo_isotermaPorDebajoDelPuntoEsPrecaucion() {
        val hours = listOf(HourlyWeather(time = "2026-11-24T12:00", temperature = 2.0, freezingLevel = 2200.0))
        assertEquals(RiskLevel.MEDIO, WeatherRisk.evaluate(hours, 2500.0))
    }

    @Test
    fun riesgo_sinHorasEsSinDatos() {
        assertEquals(RiskLevel.SIN_DATOS, WeatherRisk.evaluate(emptyList(), null))
    }

    @Test
    fun fechas_isoIdaYVuelta() {
        val millis = DateUtils.isoToMillis("2026-11-24")!!
        assertEquals("2026-11-24", DateUtils.millisToIso(millis))
        assertEquals("24/11/2026", DateUtils.isoToDisplay("2026-11-24"))
    }
}
