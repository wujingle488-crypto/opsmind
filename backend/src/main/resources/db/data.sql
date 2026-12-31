-- ==========================================================
--  OpsMind 演示数据（MySQL / H2 通用，依赖自增主键，请勿重复执行）
--  初始账号：admin/123456（管理员） zhangwei/123456（运维） wangxm/123456（普通用户）
-- ==========================================================
DELETE FROM sys_user;
INSERT INTO sys_user (username, password, real_name, role, dept, skills, phone, email, status)
VALUES ('admin', 'e10adc3949ba59abbe56e057f20f883e', '系统管理员', 'ADMIN', '信息中心', NULL, '13800000001', 'admin@opsmind.com', 1),
       ('zhangwei', 'e10adc3949ba59abbe56e057f20f883e', '张伟', 'ENGINEER', '网络运维组', '网络,VPN,防火墙', '13800000002', 'zhangwei@opsmind.com', 1),
       ('lijing', 'e10adc3949ba59abbe56e057f20f883e', '李静', 'ENGINEER', '桌面运维组', '打印机,办公软件,账号', '13800000003', 'lijing@opsmind.com', 1),
       ('wangxm', 'e10adc3949ba59abbe56e057f20f883e', '王小明', 'USER', '市场部', NULL, '13800000004', 'wangxm@opsmind.com', 1),
       ('liuyang', 'e10adc3949ba59abbe56e057f20f883e', '刘洋', 'USER', '财务部', NULL, '13800000005', 'liuyang@opsmind.com', 1);

DELETE FROM ticket;
INSERT INTO ticket (ticket_no, title, description, category, priority, status, source, reporter_id, reporter_name,
                    engineer_id, engineer_name, dept, ai_summary, ai_solution, solution, ai_resolved, score, remark,
                    create_time, assign_time, finish_time)
VALUES ('TK202612180001', '无法连接公司内网', '今天早上开始无法访问公司内网系统，但可以正常上网。昨天还是正常的。', 'NETWORK', 'HIGH', 'CLOSED',
        'MANUAL', 4, '王小明', 2, '张伟', '网络运维组', '疑似 VPN 未连接导致内网不可达', '1.检查 VPN 客户端连接状态 2.重新登录 VPN', 'VPN 客户端异常退出，重新登录后恢复', 0, 5,
        '处理很快', '2026-12-18 09:12:00', '2026-12-18 09:20:00', '2026-12-18 10:05:00'),
       ('TK202612190001', '三楼打印机无法打印', '三楼东侧打印机显示脱机，重启电脑后仍然无法打印。', 'PRINTER', 'MEDIUM', 'RESOLVED',
        'MANUAL', 5, '刘洋', 3, '李静', '桌面运维组', '打印机脱机，可能为打印队列堵塞', '1.清空打印队列 2.重新安装打印驱动', '清理打印后台服务并重装驱动后恢复', 0, NULL,
        NULL, '2026-12-19 10:30:00', '2026-12-19 10:35:00', '2026-12-19 11:20:00'),
       ('TK202612200001', 'OA 系统登录提示密码错误', '输入正确密码仍提示密码错误，已尝试三次。', 'ACCOUNT', 'HIGH', 'ASSIGNED',
        'MANUAL', 4, '王小明', 3, '李静', '桌面运维组', '账号可能被锁定', '1.确认账号状态 2.必要时重置密码', NULL, 0, NULL,
        NULL, '2026-12-20 08:55:00', '2026-12-20 09:05:00', NULL),
       ('TK202612210001', 'VPN 连接频繁掉线', 'VPN 每 10 分钟掉线一次，影响远程办公。', 'NETWORK', 'MEDIUM', 'PENDING',
        'MANUAL', 5, '刘洋', NULL, NULL, '网络运维组', 'VPN 链路不稳定', '1.更换 VPN 节点 2.检查本地网络', NULL, 0, NULL,
        NULL, '2026-12-21 14:10:00', NULL, NULL),
       ('TK202612220001', '笔记本电池鼓包', '笔记本后盖翘起，怀疑电池鼓包。', 'HARDWARE', 'HIGH', 'PENDING',
        'AI', 4, '王小明', NULL, NULL, '硬件运维组', '疑似电池鼓包，存在安全风险', '建议立即停用并更换电池', NULL, 0, NULL,
        NULL, '2026-12-22 09:40:00', NULL, NULL),
       ('TK202612230001', '新员工电脑办公软件安装', '新入职员工需要安装 Office、企业微信、钉钉。', 'SOFTWARE', 'LOW', 'CLOSED',
        'MANUAL', 5, '刘洋', 3, '李静', '桌面运维组', '办公软件安装', '按标准镜像安装', '已完成安装', 1, 5,
        'AI 给的步骤自己就能装好', '2026-12-23 15:00:00', '2026-12-23 15:10:00', '2026-12-23 15:40:00'),
       ('TK202612240001', '共享盘无法访问', '访问共享盘提示无权限。', 'NETWORK', 'MEDIUM', 'RESOLVED',
        'MANUAL', 4, '王小明', 2, '张伟', '网络运维组', '共享盘权限不足', '1.确认账号所属安全组 2.申请权限', '已加入市场部共享组', 0, NULL,
        NULL, '2026-12-24 11:20:00', '2026-12-24 11:30:00', '2026-12-24 14:00:00'),
       ('TK202612250001', '财务系统导出报表乱码', '导出 Excel 后中文显示为乱码。', 'SOFTWARE', 'LOW', 'ASSIGNED',
        'MANUAL', 5, '刘洋', 3, '李静', '桌面运维组', '导出编码问题', '1.检查系统区域设置 2.使用 UTF-8 导出', NULL, 0, NULL,
        NULL, '2026-12-25 09:05:00', '2026-12-25 09:15:00', NULL);

DELETE FROM ticket_record;
INSERT INTO ticket_record (ticket_id, action, from_status, to_status, content, operator_id, operator_name, create_time)
VALUES (1, 'CREATE', NULL, 'PENDING', '用户提交工单', 4, '王小明', '2026-12-18 09:12:00'),
       (1, 'ASSIGN', 'PENDING', 'ASSIGNED', '智能派单：网络运维组 张伟', 1, '系统管理员', '2026-12-18 09:20:00'),
       (1, 'RESOLVE', 'ASSIGNED', 'RESOLVED', 'VPN 客户端异常退出，重新登录后恢复', 2, '张伟', '2026-12-18 10:05:00'),
       (1, 'CLOSE', 'RESOLVED', 'CLOSED', '用户确认问题已解决，评分 5 分', 4, '王小明', '2026-12-18 10:15:00'),
       (2, 'CREATE', NULL, 'PENDING', '用户提交工单', 5, '刘洋', '2026-12-19 10:30:00'),
       (2, 'ASSIGN', 'PENDING', 'ASSIGNED', '智能派单：桌面运维组 李静', 1, '系统管理员', '2026-12-19 10:35:00'),
       (2, 'RESOLVE', 'ASSIGNED', 'RESOLVED', '清理打印后台服务并重装驱动后恢复', 3, '李静', '2026-12-19 11:20:00'),
       (3, 'CREATE', NULL, 'PENDING', '用户提交工单', 4, '王小明', '2026-12-20 08:55:00'),
       (3, 'ASSIGN', 'PENDING', 'ASSIGNED', '智能派单：桌面运维组 李静', 1, '系统管理员', '2026-12-20 09:05:00'),
       (4, 'CREATE', NULL, 'PENDING', '用户提交工单', 5, '刘洋', '2026-12-21 14:10:00'),
       (5, 'CREATE', NULL, 'PENDING', 'AI 助手自动创建工单', 4, '王小明', '2026-12-22 09:40:00'),
       (6, 'CREATE', NULL, 'PENDING', '用户提交工单', 5, '刘洋', '2026-12-23 15:00:00'),
       (6, 'ASSIGN', 'PENDING', 'ASSIGNED', '智能派单：桌面运维组 李静', 1, '系统管理员', '2026-12-23 15:10:00'),
       (6, 'RESOLVE', 'ASSIGNED', 'RESOLVED', '已完成安装', 3, '李静', '2026-12-23 15:40:00'),
       (6, 'CLOSE', 'RESOLVED', 'CLOSED', '用户确认问题已解决，评分 5 分', 5, '刘洋', '2026-12-23 16:00:00'),
       (7, 'CREATE', NULL, 'PENDING', '用户提交工单', 4, '王小明', '2026-12-24 11:20:00'),
       (7, 'ASSIGN', 'PENDING', 'ASSIGNED', '智能派单：网络运维组 张伟', 1, '系统管理员', '2026-12-24 11:30:00'),
       (7, 'RESOLVE', 'ASSIGNED', 'RESOLVED', '已加入市场部共享组', 2, '张伟', '2026-12-24 14:00:00'),
       (8, 'CREATE', NULL, 'PENDING', '用户提交工单', 5, '刘洋', '2026-12-25 09:05:00'),
       (8, 'ASSIGN', 'PENDING', 'ASSIGNED', '智能派单：桌面运维组 李静', 1, '系统管理员', '2026-12-25 09:15:00');
