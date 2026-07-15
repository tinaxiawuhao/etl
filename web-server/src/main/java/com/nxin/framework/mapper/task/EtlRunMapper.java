package com.nxin.framework.mapper.task;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.nxin.framework.entity.task.EtlRun;
import com.nxin.framework.vo.analytics.AnalyticsStatisticsVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

public interface EtlRunMapper extends BaseMapper<EtlRun> {

    @Select("""
            <script>
            select
              count(*) as totalCount,
              coalesce(sum(case when status = 'SUCCESS' then 1 else 0 end), 0) as successCount,
              coalesce(sum(case when status in ('FAILED','TIMEOUT','CANCELLED','SHUTDOWN') then 1 else 0 end), 0) as failureCount,
              coalesce(sum(case
                when start_time is not null and end_time is not null then extract(epoch from (end_time - start_time))
                else 0
              end), 0)::bigint as totalDurationSeconds
            from etl_run
            where project_id in
            <foreach collection="projectIds" item="projectId" open="(" separator="," close=")">
              #{projectId}
            </foreach>
              and start_time &gt;= #{startTime}
              and start_time &lt; #{endTime}
              and status in ('SUCCESS','FAILED','TIMEOUT','CANCELLED','SHUTDOWN')
            </script>
            """)
    AnalyticsStatisticsVo.SummaryRow summary(
            @Param("projectIds") List<Long> projectIds,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);

    @Select("""
            <script>
            select count(distinct shell_publish_id)
            from etl_run
            where project_id in
            <foreach collection="projectIds" item="projectId" open="(" separator="," close=")">
              #{projectId}
            </foreach>
              and shell_publish_id is not null
              and start_time &gt;= #{startTime}
              and start_time &lt; #{endTime}
            </script>
            """)
    Long activeTaskCount(
            @Param("projectIds") List<Long> projectIds,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);

    @Select("""
            <script>
            select
              date_trunc('hour', start_time) as statisticHour,
              count(*) as totalCount,
              coalesce(sum(case when status in ('FAILED','TIMEOUT','CANCELLED','SHUTDOWN') then 1 else 0 end), 0) as failureCount
            from etl_run
            where project_id in
            <foreach collection="projectIds" item="projectId" open="(" separator="," close=")">
              #{projectId}
            </foreach>
              and shell_publish_id is not null
              and start_time &gt;= #{startTime}
              and start_time &lt; #{endTime}
            group by date_trunc('hour', start_time)
            order by statisticHour
            </script>
            """)
    List<AnalyticsStatisticsVo.HourlyTrendRow> hourlyTrend(
            @Param("projectIds") List<Long> projectIds,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);

    @Select("""
            <script>
            select
              coalesce(er.shell_id, sp.shell_id) as shellId,
              max(er.shell_publish_id) as shellPublishId,
              coalesce(max(nullif(s.name, '')), max(nullif(sp.name, '')), '未命名任务') as name,
              count(*) as totalCount,
              coalesce(sum(case when er.status in ('FAILED','TIMEOUT','CANCELLED','SHUTDOWN') then 1 else 0 end), 0) as failureCount,
              coalesce(sum(case
                when er.start_time is not null and er.end_time is not null then extract(epoch from (er.end_time - er.start_time))
                else 0
              end), 0)::bigint as totalDurationSeconds
            from etl_run er
            left join kettle_shell_publish sp on er.shell_publish_id = sp.id
            left join kettle_shell s on coalesce(er.shell_id, sp.shell_id) = s.id
            where er.project_id in
            <foreach collection="projectIds" item="projectId" open="(" separator="," close=")">
              #{projectId}
            </foreach>
              and coalesce(er.shell_id, sp.shell_id) is not null
              and er.start_time &gt;= #{startTime}
              and er.start_time &lt; #{endTime}
            group by coalesce(er.shell_id, sp.shell_id)
            having coalesce(sum(case when er.status in ('FAILED','TIMEOUT','CANCELLED','SHUTDOWN') then 1 else 0 end), 0) &gt; 0
            order by failureCount desc
            limit #{limit}
            </script>
            """)
    List<AnalyticsStatisticsVo.RiskyTaskRow> riskyTasks(
            @Param("projectIds") List<Long> projectIds,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("limit") int limit);

    @Select("""
            <script>
            select status, count(*) as count
            from etl_run
            where project_id in
            <foreach collection="projectIds" item="projectId" open="(" separator="," close=")">
              #{projectId}
            </foreach>
              and coalesce(start_time, quartz_fire_time, create_time) &gt;= #{startTime}
              and coalesce(start_time, quartz_fire_time, create_time) &lt; #{endTime}
            group by status
            </script>
            """)
    List<AnalyticsStatisticsVo.StatusRow> statusDistribution(
            @Param("projectIds") List<Long> projectIds,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);
}
