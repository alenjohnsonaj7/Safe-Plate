package com.example.domain.health

import com.example.data.model.OrderStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OrderStatusTest {

    @Test
    fun forwardOnlyTransitionsMatchSpecAndRules() {
        assertEquals(listOf(OrderStatus.CONFIRMED, OrderStatus.CANCELLED), OrderStatus.PLACED.nextAllowedStatuses())
        assertEquals(listOf(OrderStatus.PREPARING, OrderStatus.CANCELLED), OrderStatus.CONFIRMED.nextAllowedStatuses())
        assertEquals(listOf(OrderStatus.OUT_FOR_DELIVERY, OrderStatus.CANCELLED), OrderStatus.PREPARING.nextAllowedStatuses())
        assertEquals(listOf(OrderStatus.DELIVERED), OrderStatus.OUT_FOR_DELIVERY.nextAllowedStatuses())
        assertTrue(OrderStatus.DELIVERED.nextAllowedStatuses().isEmpty())
        assertTrue(OrderStatus.CANCELLED.nextAllowedStatuses().isEmpty())
    }

    @Test
    fun cancellationAllowedStrictlyBeforeOutForDelivery() {
        assertTrue(OrderStatus.PLACED.canCancel)
        assertTrue(OrderStatus.CONFIRMED.canCancel)
        assertTrue(OrderStatus.PREPARING.canCancel)
        assertFalse(OrderStatus.OUT_FOR_DELIVERY.canCancel)
        assertFalse(OrderStatus.DELIVERED.canCancel)
        assertFalse(OrderStatus.CANCELLED.canCancel)
    }

    @Test
    fun terminalStatusesHaveNoNextPrimaryStatus() {
        assertTrue(OrderStatus.DELIVERED.isTerminal)
        assertTrue(OrderStatus.CANCELLED.isTerminal)
        assertNull(OrderStatus.DELIVERED.nextPrimaryStatus())
        assertNull(OrderStatus.CANCELLED.nextPrimaryStatus())
        assertFalse(OrderStatus.OUT_FOR_DELIVERY.isTerminal)
    }
}
