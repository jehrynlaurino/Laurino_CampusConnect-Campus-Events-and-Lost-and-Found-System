package com.campusconnect.campus;

import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@EnableScheduling
public class PhotoCleanup {
    private final CampusData data;
    private final CloudImages cloud;
    PhotoCleanup(CampusData data,CloudImages cloud) { this.data=data; this.cloud=cloud; }

    // Commit the compensation before calling the external service, even if the caller later rolls back.
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void reserve(String id) { enqueue(id,OffsetDateTime.now().plusHours(1)); }
    void enqueue(String id,OffsetDateTime after) {
        data.db.update("insert into image_cleanup(public_id,retry_after) values(:id,:due)",Map.of("id",id,"due",after));
    }
    void release(String id) { data.db.update("delete from image_cleanup where public_id=:id",Map.of("id",id)); }

    @Scheduled(fixedDelay=60000)
    public void retry() {
        for(var entry:data.rows("""
            select q.public_id from image_cleanup q where q.retry_after<=current_timestamp
            and not exists (select 1 from report_image i where i.public_id=q.public_id)
            order by q.retry_after limit 20
            """,Map.of())) {
            String id=(String)entry.get("public_id");
            // Claim each due job atomically. Another running worker or an attached image makes it ineligible.
            var args=Map.of("id",id,"lease",OffsetDateTime.now().plusMinutes(10));
            int claimed=data.db.update("""
                update image_cleanup set retry_after=:lease where public_id=:id and retry_after<=current_timestamp
                and not exists (select 1 from report_image where public_id=:id)
                """,args);
            if (claimed==0) continue;
            try { cloud.destroy(id); release(id); }
            catch(com.campusconnect.common.ApiException ex) {
                // The lease schedules the next attempt, including recovery after worker interruption.
            }
        }
    }
}
