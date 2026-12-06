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
 * Πίνακας room_inventory: απόθεμα ανά αίθουσα και εξάρτημα.
 * Room/component είναι LAZY ώστε το PESSIMISTIC_WRITE να κλειδώνει μόνο τη γραμμή
 * του αποθέματος. Τα queries των views κάνουν join fetch.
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
        syncId();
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
        syncId();
    }

    public Component getComponent() {
        return component;
    }

    public void setComponent(Component component) {
        this.component = component;
        syncId();
    }

    /**
     * Συγχρονίζει το RoomInventoryId με room/component πριν από persist/merge.
     * Το id υπάρχει πάντα ως αντικείμενο, γιατί το Hibernate το συμπληρώνει μόνο του.
     */
    void syncId() {
        Integer roomId = room == null ? null : room.getRoomId();
        Integer componentId = component == null ? null : component.getComponentId();
        if (id == null) {
            id = new RoomInventoryId(roomId, componentId);
        } else {
            id.setRoomId(roomId);
            id.setComponentId(componentId);
        }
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
