package com.example.compview.service;

import com.example.compview.dto.LogFilter;
import com.example.compview.dto.Page;
import com.example.compview.dto.UserOption;
import com.example.compview.model.AppUser;
import com.example.compview.model.SystemLog;
import com.example.compview.util.HibernateUtil;
import com.example.compview.util.Hql;
import com.example.compview.util.Labels;
import com.example.compview.util.Queries;

import java.util.ArrayList;
import java.util.List;

/**
 * Read-only πρόσβαση στον πίνακα {@code SystemLog}.
 *
 * <p>Δεν υπάρχει καμία εγγραφή εδώ: τα rows γράφονται αποκλειστικά από τον trigger
 * {@code trg_audit_report_request}. Το service προσφέρει δυναμικά φίλτρα
 * (ημερομηνίες, actor, τύπος ενέργειας, κείμενο) με HQL πάνω στο entity.</p>
 */
public class AuditLogService {

    public Page<SystemLog> search(LogFilter filter) {
        String like = ComponentService.normalizeLike(filter.text());
        int page = Math.max(0, filter.page());

        return HibernateUtil.read(session -> {
            Hql where = new Hql("");
            where.andIf(filter.from() == null ? null : filter.from().atStartOfDay(),
                    "l.loggedAt >= :from", "from");
            where.andIf(filter.to() == null ? null : filter.to().plusDays(1).atStartOfDay(),
                    "l.loggedAt < :to", "to");
            where.andIf(filter.actorId(), "l.actor.userId = :actorId", "actorId");
            where.andIf(filter.actionType(), "l.actionType = :actionType", "actionType");
            where.andIf(like, "(lower(l.details) like :like or lower(l.newStatus) like :like)", "like");

            long total = Queries.count(session,
                    "select count(l) from SystemLog l where 1=1", where);
            List<SystemLog> rows = Queries.list(session,
                    "select l from SystemLog l "
                            + "left join fetch l.actor "
                            + "left join fetch l.responsible "
                            + "left join fetch l.report "
                            + "where 1=1",
                    SystemLog.class, where,
                    "l.loggedAt desc, l.logId desc",
                    page * filter.pageSize(), filter.pageSize());
            return new Page<>(rows, total, page, filter.pageSize());
        });
    }

    /** Χρήστες που εμφανίζονται ως actor, για το αντίστοιχο combo. */
    public List<UserOption> findActorOptions() {
        List<AppUser> users = HibernateUtil.read(session -> session.createQuery(
                        "select u from AppUser u order by u.lastName, u.firstName", AppUser.class)
                .getResultList());
        List<UserOption> options = new ArrayList<>(users.size());
        for (AppUser user : users) {
            options.add(new UserOption(user.getUserId(), Labels.personName(user)));
        }
        return options;
    }

    /** Διακριτοί τύποι ενέργειας που υπάρχουν στο log. */
    public List<String> findActionTypes() {
        return HibernateUtil.read(session -> session.createQuery(
                        "select distinct l.actionType from SystemLog l "
                                + "where l.actionType is not null order by l.actionType",
                        String.class)
                .getResultList());
    }
}
