package com.example.compview.model;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;

import java.io.Serializable;

/**
 * Table {@code room_inventory(room_id, component_id, total_quantity,
 * min_threshold)}.
 * Composite primary key: (room_id, component_id).
 *
 * <p>Οι συσχετίσεις {@code room}/{@code component} είναι {@code LAZY} ώστε το
 * κλείδωμα {@code PESSIMISTIC_WRITE} (βλ. {@code InventoryService}) να παράγει
 * {@code SELECT ... FOR UPDATE} μόνο στη γραμμή του αποθέματος, χωρίς joins. Τα
 * queries των views κάνουν ρητά {@code join fetch}.</p>
 */
@Entity
@Table(name = "room_inventory")
public class RoomInventory implements Serializable {

    private static final long serialVersionUID = 1L;

    @EmbeddedId
    private RoomInventoryId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("roomId")
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("componentId")
    @JoinColumn(name = "component_id", nullable = false)
    private Component component;

    @Column(name = "total_quantity", nullable = false)
    private Integer totalQuantity = 0;

    @Column(name = "min_threshold", nullable = false)
    private Integer minThreshold = 0;

    public RoomInventory() {
    }

    public RoomInventory(Room room, Component component) {
        this.room = room;
        this.component = component;
        this.id = new RoomInventoryId(
                room != null ? room.getRoomId() : null,
                component != null ? component.getComponentId() : null);
    }

    public RoomInventoryId getId() {
        return id;
    }

    public void setId(RoomInventoryId id) {
        this.id = id;
    }

    public Room getRoom() {
        return room;
    }

    public void setRoom(Room room) {
        this.room = room;
    }

    public Component getComponent() {
        return component;
    }

    public void setComponent(Component component) {
        this.component = component;
    }

    public Integer getTotalQuantity() {
        return totalQuantity;
    }

    public void setTotalQuantity(Integer totalQuantity) {
        this.totalQuantity = totalQuantity;
    }

    public Integer getMinThreshold() {
        return minThreshold;
    }

    public void setMinThreshold(Integer minThreshold) {
        this.minThreshold = minThreshold;
    }

    /** Convenience flag used by the UI badges ("LOW" / "OUT" / "OK"). */
    public boolean isBelowThreshold() {
        return totalQuantity != null && minThreshold != null && totalQuantity < minThreshold;
    }

    @Override
    public String toString() {
        return "RoomInventory{room=" + (room != null ? room.getRoomCode() : null)
                + ", component=" + (component != null ? component.getComponentCode() : null)
                + ", totalQuantity=" + totalQuantity + '}';
    }
}
