package com.unbora.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class OpeningHoursTest {
    private fun hours(value: String) = OpeningHours.parse(value)!!
    private fun at(day: Int, hour: Int, minute: Int = 0) = Moment(day, hour * 60 + minute)

    @Test fun `fecha depois da meia-noite`() {
        val bar = hours("Su-Fr 17:00-00:15")
        assertEquals(195, bar.closesIn(at(5, 21)))
        assertEquals(10, bar.closesIn(at(6, 0, 5)))
        assertNull(bar.closesIn(at(6, 20)))
    }

    @Test fun `madrugada de domingo vem do sabado`() =
        assertEquals(60, hours("Fr-Sa 10:00-05:00").closesIn(at(0, 4)))

    @Test fun `regra seguinte substitui o dia`() {
        val place = hours("Mo-Su 10:00-22:00; Mo off")
        assertNull(place.closesIn(at(1, 12)))
        assertEquals(600, place.closesIn(at(2, 12)))
    }

    @Test fun `dois turnos e feriado`() {
        val split = hours("Mo-Sa 10:00-13:00,17:00-20:00")
        assertFalse(split.isOpen(at(1, 14)))
        assertEquals(180, split.opensIn(at(1, 14)))
        assertEquals(360, hours("Mo off; Tu-Fr 09:00-19:00; Sa-Su, PH 12:00-18:00").closesIn(at(0, 12)))
    }

    @Test fun `sempre aberto`() {
        assertEquals(OpeningHours.ALWAYS, hours("24/7").closesIn(at(3, 3)))
        assertEquals(OpeningHours.ALWAYS, hours("00:00-24:00").closesIn(at(3, 3)))
    }

    @Test fun `proxima abertura na outra semana`() =
        assertEquals(7 * 1440 - 120, hours("Mo 10:00-12:00").opensIn(at(1, 12)))

    @Test fun `formatos reais do catalogo sao lidos`() = listOf(
        "Su 11:00-23:00; Mo off; Tu-We 11:00-23:00; Th 11:00-00:00; Fr-Sa,Th 11:00-01:00",
        "Su, Tu-Th 10:00-00:00; Fr-Sa 10:00-01:00", "11:00-24:00", "We-Th 12:00-23:00; PH off",
    ).forEach { assertNotNull(it, OpeningHours.parse(it)) }

    @Test fun `formato desconhecido nao vira palpite`() = listOf(
        null, "", "sunset-22:00", "Mo-Fr 10:00+", "Jan-Mar 10:00-12:00", "ligar antes",
    ).forEach { assertNull(it, OpeningHours.parse(it)) }

    @Test fun `hora legivel`() {
        assertEquals("21h15", clockLabel(1275))
        assertEquals("0h", clockLabel(1440))
        assertEquals("1h05", clockLabel(1505))
    }
}
