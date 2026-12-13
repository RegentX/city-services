package ru.course.cityservices.feature.catalog

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

// Маршрут хранит номер услуги и восстанавливается после сериализации (П6, ADR-005)
class CatalogRoutesTest {

    @Test
    fun `ServiceDetail сохраняет serviceId при сериализации`() {
        val route = ServiceDetail(serviceId = 42)

        val restored = Json.decodeFromString<ServiceDetail>(string = Json.encodeToString(value = route))

        assertEquals(route, restored)
        assertEquals(42L, restored.serviceId)
    }

    @Test
    fun `в маршруте ServiceDetail только номер услуги`() {
        assertEquals("""{"serviceId":42}""", Json.encodeToString(value = ServiceDetail(serviceId = 42)))
    }

    @Test
    fun `Catalog восстанавливается тем же объектом`() {
        assertEquals(Catalog, Json.decodeFromString<Catalog>(string = Json.encodeToString(value = Catalog)))
    }
}
