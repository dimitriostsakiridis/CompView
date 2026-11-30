package com.example.compview.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;

/**
 * Composite primary key of {@code room_inventory}: (room_id, component_id).
 */
@Embeddable
public class RoomInventoryId implements Serializable {

    private static final long serialVersionUID = 1L;

    @Column(name = "room_id", nullable = false)
    private Integer roomId;

    @Column(name = "component_id", nullable = false)
    private Integer componentId;

    public RoomInventoryId() {
    }

    public RoomInventoryId(Integer roomId, Integer componentId) {
        this.roomId = roomId;
        this.componentId = componentId;
    }

    public Integer getRoomId() {
        return roomId;
    }

    public void setRoomId(Integer roomId) {
        this.roomId = roomId;
    }

    public Integer getComponentId() {
        return componentId;
    }

    public void setComponentId(Integer componentId) {
        this.componentId = componentId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof RoomInventoryId that)) {
            return false;
        }
        return Objects.equals(roomId, that.roomId)
                && Objects.equals(componentId, that.componentId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(roomId, componentId);
    }

    @Override
    public String toString() {
        return "RoomInventoryId{roomId=" + roomId + ", componentId=" + componentId + '}';
    }
}
