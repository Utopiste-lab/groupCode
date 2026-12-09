package group8.resort.domain;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;

public record RoomCommand(long roomId, String number, RoomType type, BigDecimal nightlyRate, int capacity, String facilities, RoomStatus status, Integer inventoryTotal) {
    public RoomCommand(long roomId, String number, RoomType type, BigDecimal nightlyRate, int capacity, String facilities, RoomStatus status) {
        this(roomId, number, type, nightlyRate, capacity, facilities, status, null);
    }
}
