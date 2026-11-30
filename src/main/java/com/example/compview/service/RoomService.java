package com.example.compview.service;

import com.example.compview.model.Department;
import com.example.compview.model.Room;
import com.example.compview.util.HibernateUtil;
import com.example.compview.util.Hql;
import com.example.compview.util.Queries;

import java.util.List;

/**
 * Αναγνώσεις αιθουσών/τμημάτων — βάση για τα combos φίλτρων και για την αίθουσα
 * ευθύνης του {@code LAB_MANAGER}.
 */
public class RoomService {

    public List<Room> findAll() {
        return HibernateUtil.read(session -> session.createQuery(
                        "select r from Room r "
                                + "left join fetch r.department "
                                + "left join fetch r.responsibleUser "
                                + "order by r.roomCode",
                        Room.class)
                .getResultList());
    }

    public Room findById(Integer roomId) {
        if (roomId == null) {
            return null;
        }
        return HibernateUtil.read(session -> session.createQuery(
                        "select r from Room r "
                                + "left join fetch r.department "
                                + "left join fetch r.responsibleUser "
                                + "where r.roomId = :roomId",
                        Room.class)
                .setParameter("roomId", roomId)
                .setMaxResults(1)
                .getResultList()
                .stream()
                .findFirst()
                .orElse(null));
    }

    /** Η αίθουσα για την οποία είναι υπεύθυνος ο χρήστης ({@code responsible_user_id} είναι UNIQUE). */
    public Room findResponsibleRoom(Integer userId) {
        if (userId == null) {
            return null;
        }
        Hql where = new Hql("");
        where.and("r.responsibleUser.userId = :userId", "userId", userId);
        return HibernateUtil.read(session -> Queries.first(session,
                "select r from Room r "
                        + "left join fetch r.department "
                        + "left join fetch r.responsibleUser "
                        + "where 1=1",
                Room.class, where));
    }

    /** Το πρώτο τμήμα (το seed έχει ένα) — χρησιμοποιείται για τη λίστα ελλείψεων. */
    public Department findPrimaryDepartment() {
        return HibernateUtil.read(session -> session.createQuery(
                        "select d from Department d left join fetch d.campus order by d.departmentId",
                        Department.class)
                .setMaxResults(1)
                .getResultList()
                .stream()
                .findFirst()
                .orElse(null));
    }

    public long countRooms() {
        return HibernateUtil.read(session ->
                session.createQuery("select count(r) from Room r", Long.class).getSingleResult());
    }
}
