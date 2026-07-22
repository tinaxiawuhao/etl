-- ============================================================
-- 弈擎智能 业务表 DDL (PostgreSQL)
-- ============================================================

-- auth_user
CREATE TABLE IF NOT EXISTS auth_user (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255),
    email VARCHAR(255),
    password VARCHAR(255),
    gender VARCHAR(50),
    mobile VARCHAR(50),
    wechat VARCHAR(255),
    birth_date TIMESTAMP,
    status VARCHAR(50),
    create_time TIMESTAMP,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- auth_resource
CREATE TABLE IF NOT EXISTS auth_resource (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(255),
    name VARCHAR(255),
    category VARCHAR(50),
    level VARCHAR(50),
    status VARCHAR(50),
    create_time TIMESTAMP,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- auth_privilege
CREATE TABLE IF NOT EXISTS auth_privilege (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255),
    resource_id BIGINT,
    category VARCHAR(50),
    status VARCHAR(50),
    create_time TIMESTAMP,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- auth_log
CREATE TABLE IF NOT EXISTS auth_log (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT,
    privilege_id BIGINT,
    action VARCHAR(50),
    action_time TIMESTAMP,
    operator VARCHAR(255)
);

-- auth_login_log
CREATE TABLE IF NOT EXISTS auth_login_log (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT,
    username VARCHAR(255),
    login_time TIMESTAMP,
    ip VARCHAR(255),
    user_agent TEXT,
    browser VARCHAR(255),
    os VARCHAR(255),
    device_type VARCHAR(50),
    status VARCHAR(50),
    message TEXT
);

-- auth_apply
CREATE TABLE IF NOT EXISTS auth_apply (
    id BIGSERIAL PRIMARY KEY,
    privilege_id BIGINT,
    reason TEXT,
    expire_date TIMESTAMP,
    audit_status VARCHAR(50),
    status VARCHAR(50),
    create_time TIMESTAMP,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- basic_project
CREATE TABLE IF NOT EXISTS basic_project (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255),
    user_id BIGINT,
    description TEXT,
    status VARCHAR(50),
    create_time TIMESTAMP,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- basic_datasource
CREATE TABLE IF NOT EXISTS basic_datasource (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255),
    category VARCHAR(50),
    generic BOOLEAN,
    project_id BIGINT,
    use_cursor BOOLEAN,
    use_pool BOOLEAN,
    username VARCHAR(255),
    password VARCHAR(255),
    parameter TEXT,
    pool_initial INTEGER,
    pool_initial_size INTEGER,
    pool_max_active INTEGER,
    pool_max_idle INTEGER,
    pool_max_size INTEGER,
    pool_max_wait INTEGER,
    pool_min_idle INTEGER,
    schema_name VARCHAR(255),
    host VARCHAR(255),
    port INTEGER,
    data_space VARCHAR(255),
    index_space VARCHAR(255),
    driver VARCHAR(255),
    url TEXT,
    charset VARCHAR(50),
    status VARCHAR(50),
    create_time TIMESTAMP,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- basic_ftp
CREATE TABLE IF NOT EXISTS basic_ftp (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255),
    category VARCHAR(50),
    project_id BIGINT,
    username VARCHAR(255),
    password VARCHAR(255),
    use_private_key BOOLEAN,
    private_key TEXT,
    private_key_password VARCHAR(255),
    host VARCHAR(255),
    port INTEGER,
    proxy_category VARCHAR(50),
    proxy_host VARCHAR(255),
    proxy_port INTEGER,
    proxy_username VARCHAR(255),
    proxy_password VARCHAR(255),
    status VARCHAR(50),
    create_time TIMESTAMP,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- basic_dictionary
CREATE TABLE IF NOT EXISTS basic_dictionary (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(255),
    name VARCHAR(255),
    description TEXT,
    status VARCHAR(50),
    create_time TIMESTAMP,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- basic_dictionary_item
CREATE TABLE IF NOT EXISTS basic_dictionary_item (
    id BIGSERIAL PRIMARY KEY,
    dictionary_id BIGINT,
    name VARCHAR(255),
    value VARCHAR(255),
    description TEXT,
    status VARCHAR(50),
    create_time TIMESTAMP,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- basic_table_metadata
CREATE TABLE IF NOT EXISTS basic_table_metadata (
    id BIGSERIAL PRIMARY KEY,
    datasource_id BIGINT,
    datasource_name VARCHAR(255),
    catalog_name VARCHAR(255),
    schema_name VARCHAR(255),
    table_name VARCHAR(255),
    table_type VARCHAR(50),
    table_comment TEXT,
    status VARCHAR(50),
    create_time TIMESTAMP,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- basic_field_metadata
CREATE TABLE IF NOT EXISTS basic_field_metadata (
    id BIGSERIAL PRIMARY KEY,
    table_metadata_id BIGINT,
    field_name VARCHAR(255),
    field_comment TEXT,
    field_type VARCHAR(50),
    data_type INTEGER,
    column_size INTEGER,
    decimal_digits INTEGER,
    nullable BOOLEAN,
    ordinal_position INTEGER,
    primary_key BOOLEAN,
    foreign_key BOOLEAN,
    foreign_table_name VARCHAR(255),
    foreign_field_name VARCHAR(255),
    index_name VARCHAR(255),
    index_type VARCHAR(50),
    unique_index BOOLEAN,
    status VARCHAR(50),
    create_time TIMESTAMP,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- kettle_shell
CREATE TABLE IF NOT EXISTS kettle_shell (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255),
    project_id BIGINT,
    parent_id BIGINT,
    category VARCHAR(50),
    executable BOOLEAN,
    reference TEXT,
    streaming VARCHAR(50),
    graph_xml TEXT,
    kettle_xml TEXT,
    description TEXT,
    status VARCHAR(50),
    create_time TIMESTAMP,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- kettle_shell_publish
CREATE TABLE IF NOT EXISTS kettle_shell_publish (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255),
    deploy_time TIMESTAMP,
    description TEXT,
    prod VARCHAR(10),
    reference TEXT,
    streaming VARCHAR(50),
    task_id VARCHAR(255),
    graph_xml TEXT,
    kettle_xml TEXT,
    project_id BIGINT,
    shell_id BIGINT,
    status VARCHAR(50),
    create_time TIMESTAMP,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- kettle_shell_step_field_metadata
CREATE TABLE IF NOT EXISTS kettle_shell_step_field_metadata (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT,
    shell_id BIGINT,
    step_id VARCHAR(255),
    step_name VARCHAR(255),
    step_type VARCHAR(255),
    field_direction VARCHAR(50),
    field_name VARCHAR(255),
    field_type VARCHAR(255),
    field_length BIGINT,
    field_precision BIGINT,
    field_origin VARCHAR(255),
    field_comment TEXT,
    field_order INTEGER,
    record_kind VARCHAR(50),
    error_message TEXT,
    create_time TIMESTAMP
);

-- kettle_shell_publish_step_field_metadata
CREATE TABLE IF NOT EXISTS kettle_shell_publish_step_field_metadata (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT,
    shell_id BIGINT,
    shell_publish_id BIGINT,
    step_id VARCHAR(255),
    step_name VARCHAR(255),
    step_type VARCHAR(255),
    field_direction VARCHAR(50),
    field_name VARCHAR(255),
    field_type VARCHAR(255),
    field_length BIGINT,
    field_precision BIGINT,
    field_origin VARCHAR(255),
    field_comment TEXT,
    field_order INTEGER,
    record_kind VARCHAR(50),
    error_message TEXT,
    create_time TIMESTAMP
);

-- kettle_running_process
CREATE TABLE IF NOT EXISTS kettle_running_process (
    id BIGSERIAL PRIMARY KEY,
    category VARCHAR(50),
    instance_id VARCHAR(255),
    instance_name VARCHAR(255),
    owner VARCHAR(255),
    prod VARCHAR(10),
    project_id BIGINT,
    shell_id BIGINT,
    shell_publish_id BIGINT,
    status VARCHAR(50),
    create_time TIMESTAMP,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- kettle_component_meta
CREATE TABLE IF NOT EXISTS kettle_component_meta (
    id BIGSERIAL PRIMARY KEY,
    component_type VARCHAR(50),
    name VARCHAR(255),
    category VARCHAR(50),
    category_name VARCHAR(255),
    icon VARCHAR(255),
    description TEXT,
    shell_type VARCHAR(50),
    max_input INTEGER,
    max_output INTEGER,
    has_error_port BOOLEAN,
    prerequisites TEXT,
    form_schema TEXT,
    form_schema_version INTEGER,
    status VARCHAR(50),
    create_time TIMESTAMP,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- kettle_component_property
CREATE TABLE IF NOT EXISTS kettle_component_property (
    id BIGSERIAL PRIMARY KEY,
    component_id BIGINT,
    parent_id BIGINT,
    field_name VARCHAR(255),
    display_name VARCHAR(255),
    field_type VARCHAR(50),
    required BOOLEAN,
    default_value VARCHAR(255),
    options TEXT,
    options_source VARCHAR(255),
    ref_type VARCHAR(50),
    constraints TEXT,
    description TEXT,
    form_json_path VARCHAR(255),
    form_value_example TEXT,
    sort_order INTEGER,
    create_time TIMESTAMP,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- kettle_property_option_mapping
CREATE TABLE IF NOT EXISTS kettle_property_option_mapping (
    id BIGSERIAL PRIMARY KEY,
    property_id BIGINT,
    option_key VARCHAR(255),
    status VARCHAR(50),
    create_time TIMESTAMP,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    modify_time TIMESTAMP
);

-- kettle_attachment_storage
CREATE TABLE IF NOT EXISTS kettle_attachment_storage (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT,
    shell_id BIGINT,
    shell_name VARCHAR(255),
    shell_parent_id BIGINT,
    component VARCHAR(255),
    component_id VARCHAR(255),
    category INTEGER,
    storage_dir VARCHAR(255),
    storage_dir_relative VARCHAR(255),
    status VARCHAR(50),
    create_time TIMESTAMP,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- sys_config
CREATE TABLE IF NOT EXISTS sys_config (
    id BIGSERIAL PRIMARY KEY,
    config_key VARCHAR(255) UNIQUE,
    config_value TEXT,
    name VARCHAR(255),
    description TEXT,
    status VARCHAR(50),
    creator VARCHAR(255),
    modifier VARCHAR(255),
    create_time TIMESTAMP,
    modify_time TIMESTAMP
);

-- etl_run
CREATE TABLE IF NOT EXISTS etl_run (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT,
    shell_id BIGINT,
    shell_publish_id BIGINT,
    schedule_task_id VARCHAR(255),
    quartz_fire_time TIMESTAMP,
    dispatch_time TIMESTAMP,
    start_time TIMESTAMP,
    end_time TIMESTAMP,
    status VARCHAR(50),
    run_type VARCHAR(50),
    worker_id VARCHAR(255),
    instance_id VARCHAR(255),
    running_process_id BIGINT,
    log_channel_id VARCHAR(255),
    retry_count INTEGER DEFAULT 0,
    heartbeat_time TIMESTAMP,
    error_message TEXT,
    create_time TIMESTAMP,
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- etl_run_step_metric
CREATE TABLE IF NOT EXISTS etl_run_step_metric (
    id BIGSERIAL PRIMARY KEY,
    etl_run_id BIGINT,
    step_name VARCHAR(255),
    step_copy VARCHAR(255),
    lines_read BIGINT,
    lines_written BIGINT,
    lines_input BIGINT,
    lines_output BIGINT,
    lines_updated BIGINT,
    lines_rejected BIGINT,
    errors BIGINT,
    duration_ms BIGINT,
    speed VARCHAR(50),
    status VARCHAR(50),
    create_time TIMESTAMP,
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- worker_instance
CREATE TABLE IF NOT EXISTS worker_instance (
    id BIGSERIAL PRIMARY KEY,
    worker_id VARCHAR(255) NOT NULL,
    host VARCHAR(255),
    port INTEGER,
    status VARCHAR(50),
    running_count INTEGER DEFAULT 0,
    max_concurrency INTEGER DEFAULT 1,
    last_heartbeat_time TIMESTAMP,
    create_time TIMESTAMP,
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0,
    CONSTRAINT uq_worker_instance_worker_id UNIQUE (worker_id)
);

-- log_history
CREATE TABLE IF NOT EXISTS log_history (
    id BIGSERIAL PRIMARY KEY,
    etl_run_id BIGINT,
    shell_publish_id BIGINT,
    shell_id BIGINT,
    project_id BIGINT,
    log_channel_id VARCHAR(255),
    content TEXT,
    create_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- lineage_asset
CREATE TABLE IF NOT EXISTS lineage_asset (
    id BIGSERIAL PRIMARY KEY,
    asset_type VARCHAR(50),
    asset_key VARCHAR(255),
    asset_name VARCHAR(255),
    datasource_id BIGINT,
    datasource_name VARCHAR(255),
    schema_name VARCHAR(255),
    table_name VARCHAR(255),
    location VARCHAR(255),
    project_id BIGINT,
    status VARCHAR(50),
    create_time TIMESTAMP,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- lineage_relation
CREATE TABLE IF NOT EXISTS lineage_relation (
    id BIGSERIAL PRIMARY KEY,
    source_asset_id BIGINT,
    target_asset_id BIGINT,
    shell_id BIGINT,
    root_shell_id BIGINT,
    project_id BIGINT,
    step_name VARCHAR(255),
    step_type VARCHAR(50),
    relation_type VARCHAR(50),
    confidence VARCHAR(50),
    evidence TEXT,
    status VARCHAR(50),
    create_time TIMESTAMP,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- lineage_analysis_log
CREATE TABLE IF NOT EXISTS lineage_analysis_log (
    id BIGSERIAL PRIMARY KEY,
    shell_id BIGINT,
    project_id BIGINT,
    status VARCHAR(50),
    message TEXT,
    relation_count INTEGER,
    column_mapping_count INTEGER,
    started_at TIMESTAMP,
    finished_at TIMESTAMP,
    create_time TIMESTAMP,l
    creator VARCHAR(255),
    modifier VARCHAR(255),
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- lineage_run
CREATE TABLE IF NOT EXISTS lineage_run (
    id BIGSERIAL PRIMARY KEY,
    etl_run_id BIGINT,
    project_id BIGINT,
    shell_id BIGINT,
    root_shell_id BIGINT,
    shell_publish_id BIGINT,
    status_flag VARCHAR(50),
    create_time TIMESTAMP,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- lineage_run_relation
CREATE TABLE IF NOT EXISTS lineage_run_relation (
    id BIGSERIAL PRIMARY KEY,
    lineage_run_id BIGINT,
    lineage_relation_id BIGINT,
    project_id BIGINT,
    shell_id BIGINT,
    root_shell_id BIGINT,
    source_asset_id BIGINT,
    target_asset_id BIGINT,
    step_name VARCHAR(255),
    step_type VARCHAR(50),
    relation_type VARCHAR(50),
    confidence VARCHAR(50),
    evidence TEXT,
    status_flag VARCHAR(50),
    create_time TIMESTAMP,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- lineage_field_mapping
CREATE TABLE IF NOT EXISTS lineage_field_mapping (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT,
    shell_id BIGINT,
    root_shell_id BIGINT,
    source_asset_id BIGINT,
    source_field VARCHAR(255),
    target_asset_id BIGINT,
    target_field VARCHAR(255),
    step_name VARCHAR(255),
    step_type VARCHAR(50),
    mapping_type VARCHAR(50),
    expression TEXT,
    confidence VARCHAR(50),
    evidence TEXT,
    status_flag VARCHAR(50),
    create_time TIMESTAMP,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- lineage_run_field_mapping
CREATE TABLE IF NOT EXISTS lineage_run_field_mapping (
    id BIGSERIAL PRIMARY KEY,
    lineage_run_id BIGINT,
    lineage_field_mapping_id BIGINT,
    lineage_run_relation_id BIGINT,
    project_id BIGINT,
    shell_id BIGINT,
    root_shell_id BIGINT,
    source_asset_id BIGINT,
    source_field VARCHAR(255),
    target_asset_id BIGINT,
    target_field VARCHAR(255),
    step_name VARCHAR(255),
    step_type VARCHAR(50),
    mapping_type VARCHAR(50),
    expression TEXT,
    confidence VARCHAR(50),
    evidence TEXT,
    status_flag VARCHAR(50),
    create_time TIMESTAMP,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- ai_chat_session
CREATE TABLE IF NOT EXISTS ai_chat_session (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT,
    shell_id BIGINT,
    project_id BIGINT,
    shell_category VARCHAR(50),
    conversation_scope VARCHAR(50),
    component_key VARCHAR(255),
    component_type VARCHAR(50),
    component_name VARCHAR(255),
    title VARCHAR(255),
    current_round INTEGER DEFAULT 0,
    orchestration_stage VARCHAR(50),
    orchestration_context TEXT,
    status VARCHAR(50),
    last_active_time TIMESTAMP,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    create_time TIMESTAMP,
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- ai_chat_message
CREATE TABLE IF NOT EXISTS ai_chat_message (
    id BIGSERIAL PRIMARY KEY,
    session_id BIGINT,
    round_no INTEGER,
    request_id VARCHAR(255),
    role VARCHAR(50),
    content TEXT,
    extracted_xml TEXT,
    command_type VARCHAR(50),
    command_payload TEXT,
    status VARCHAR(50),
    error_message TEXT,
    prompt_versions VARCHAR(255),
    creator VARCHAR(255),
    modifier VARCHAR(255),
    create_time TIMESTAMP,
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- ai_prompt_template
CREATE TABLE IF NOT EXISTS ai_prompt_template (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(255),
    version INTEGER DEFAULT 0,
    name VARCHAR(255),
    content TEXT,
    sort_order INTEGER,
    status VARCHAR(50),
    change_note TEXT,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    create_time TIMESTAMP,
    modify_time TIMESTAMP
);

-- ai_enum_mapping
CREATE TABLE IF NOT EXISTS ai_enum_mapping (
    id BIGSERIAL PRIMARY KEY,
    datasource_id BIGINT,
    table_metadata_id BIGINT,
    field_metadata_id BIGINT,
    table_name VARCHAR(255),
    column_name VARCHAR(255),
    enum_value VARCHAR(255),
    enum_label VARCHAR(255),
    business_meaning TEXT,
    source_type VARCHAR(50),
    status VARCHAR(50),
    creator VARCHAR(255),
    modifier VARCHAR(255),
    create_time TIMESTAMP,
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- ai_table_association
CREATE TABLE IF NOT EXISTS ai_table_association (
    id BIGSERIAL PRIMARY KEY,
    datasource_id BIGINT,
    source_table_metadata_id BIGINT,
    source_field_metadata_id BIGINT,
    target_table_metadata_id BIGINT,
    target_field_metadata_id BIGINT,
    source_table_name VARCHAR(255),
    source_field_name VARCHAR(255),
    target_table_name VARCHAR(255),
    target_field_name VARCHAR(255),
    join_type VARCHAR(50),
    association_type VARCHAR(50),
    confidence NUMERIC(5,4),
    confidence_level VARCHAR(50),
    source_type VARCHAR(50),
    description TEXT,
    status VARCHAR(50),
    creator VARCHAR(255),
    modifier VARCHAR(255),
    create_time TIMESTAMP,
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- ai_metadata_alias
CREATE TABLE IF NOT EXISTS ai_metadata_alias (
    id BIGSERIAL PRIMARY KEY,
    datasource_id BIGINT,
    table_metadata_id BIGINT,
    field_metadata_id BIGINT,
    table_name VARCHAR(255),
    field_name VARCHAR(255),
    alias VARCHAR(255),
    alias_scope VARCHAR(50),
    alias_type VARCHAR(50),
    source_type VARCHAR(50),
    confidence NUMERIC(5,4),
    status VARCHAR(50),
    creator VARCHAR(255),
    modifier VARCHAR(255),
    create_time TIMESTAMP,
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- ai_semantic_state
CREATE TABLE IF NOT EXISTS ai_semantic_state (
    id BIGSERIAL PRIMARY KEY,
    session_id BIGINT,
    scope VARCHAR(50),
    component_key VARCHAR(255),
    component_type VARCHAR(50),
    state_json TEXT,
    status VARCHAR(50),
    creator VARCHAR(255),
    modifier VARCHAR(255),
    create_time TIMESTAMP,
    modify_time TIMESTAMP,
    version INTEGER DEFAULT 0
);

-- ai_semantic_state_event
CREATE TABLE IF NOT EXISTS ai_semantic_state_event (
    id BIGSERIAL PRIMARY KEY,
    session_id BIGINT,
    state_id BIGINT,
    request_id VARCHAR(255),
    source VARCHAR(50),
    user_message TEXT,
    patch_json TEXT,
    before_json TEXT,
    after_json TEXT,
    status VARCHAR(50),
    error_message TEXT,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    create_time TIMESTAMP,
    modify_time TIMESTAMP
);

-- ai_ir_audit_record
CREATE TABLE IF NOT EXISTS ai_ir_audit_record (
    id BIGSERIAL PRIMARY KEY,
    request_id VARCHAR(255),
    session_id BIGINT,
    shell_id BIGINT,
    message_id BIGINT,
    tool_name VARCHAR(255),
    artifact_type VARCHAR(50),
    artifact_json TEXT,
    status VARCHAR(50),
    trace_id VARCHAR(255),
    parent_record_id BIGINT,
    creator VARCHAR(255),
    modifier VARCHAR(255),
    create_time TIMESTAMP,
    modify_time TIMESTAMP
);

-- metadata_vector (pgvector, required for AI)
CREATE TABLE IF NOT EXISTS metadata_vector (
    id VARCHAR(255) NOT NULL,
    collection VARCHAR(255) NOT NULL,
    embedding vector(1536),
    document TEXT,
    metadata JSONB,
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    modify_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id, collection)
);

-- auth_user_privilege
CREATE TABLE IF NOT EXISTS auth_user_privilege (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT,
    privilege_id BIGINT,
    expire_date TIMESTAMP
);

-- ============================================================
-- 种子数据 - 权限资源
-- 与前端路由 (ui/.../router/routes/modules/*.ts) 及后端 @SaCheckPermission 严格对齐
-- 每个前端菜单项对应一个独立资源，无冗余、无遗漏
-- 支持重复导入：先清理系统级(level 0/1)旧数据，再以连续 ID 重新插入
-- ============================================================

-- 清理系统级资源（level 0/1）及其关联的权限和用户映射，为连续 ID 重新插入腾出空间
DELETE FROM auth_user_privilege WHERE privilege_id IN (
    SELECT id FROM auth_privilege WHERE resource_id IN (
        SELECT id FROM auth_resource WHERE level IN ('0', '1')
    )
);
DELETE FROM auth_privilege WHERE resource_id IN (
    SELECT id FROM auth_resource WHERE level IN ('0', '1')
);
DELETE FROM auth_resource WHERE level IN ('0', '1');

INSERT INTO auth_resource (id, code, name, category, level, status, create_time, creator, modify_time, modifier, version) VALUES
(1,  'ROOT',           'ROOT',           'ROOT',     '0', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1),
(2,  'PROJECT',        '工程管理',        'BASIC',    '1', '1', now(), 'SYSTEM', now(), 'SYSTEM', 0),
(3,  'DATASOURCE',     '数据源管理',      'BASIC',    '1', '1', now(), 'SYSTEM', now(), 'SYSTEM', 0),
(4,  'FTP',            'FTP管理',        'BASIC',    '1', '1', now(), 'SYSTEM', now(), 'SYSTEM', 0),
(5,  'METADATA',       '元数据管理',      'BASIC',    '1', '1', now(), 'SYSTEM', now(), 'SYSTEM', 0),
(6,  'APPLY',          '权限申请',        'AUTH',     '1', '1', now(), 'SYSTEM', now(), 'SYSTEM', 0),
(7,  'PRIVILEGE',      '权限管理',        'SYSTEM',   '1', '1', now(), 'SYSTEM', now(), 'SYSTEM', 0),
(8,  'DESIGNER',       '在线设计',        'ETL',      '1', '1', now(), 'SYSTEM', now(), 'SYSTEM', 0),
(9,  'PUBLISH',        '脚本部署',        'ETL',      '1', '1', now(), 'SYSTEM', now(), 'SYSTEM', 0),
(10, 'LINEAGE',        '数据血缘',        'ETL',      '1', '1', now(), 'SYSTEM', now(), 'SYSTEM', 0),
(11, 'TRACE',          '数据溯源',        'ETL',      '1', '1', now(), 'SYSTEM', now(), 'SYSTEM', 0),
(12, 'BATCH',          '批处理任务管理',  'SCHEDULE', '1', '1', now(), 'SYSTEM', now(), 'SYSTEM', 0),
(13, 'STREAMING',      '流处理任务管理',  'SCHEDULE', '1', '1', now(), 'SYSTEM', now(), 'SYSTEM', 0),
(14, 'PROCESS',        '任务子进程管理',  'SCHEDULE', '1', '1', now(), 'SYSTEM', now(), 'SYSTEM', 0),
(15, 'DICTIONARY',     '字典管理',        'SYSTEM',   '1', '1', now(), 'SYSTEM', now(), 'SYSTEM', 0),
(16, 'PROMPT_TEMPLATE','提示词管理',      'SYSTEM',   '1', '1', now(), 'SYSTEM', now(), 'SYSTEM', 0),
(17, 'CONFIG',         '配置中心',        'SYSTEM',   '1', '1', now(), 'SYSTEM', now(), 'SYSTEM', 0),
(18, 'USER',           '用户管理',        'SYSTEM',   '1', '1', now(), 'SYSTEM', now(), 'SYSTEM', 0)
ON CONFLICT (id) DO UPDATE SET
    code = EXCLUDED.code,
    name = EXCLUDED.name,
    category = EXCLUDED.category,
    level = EXCLUDED.level,
    status = EXCLUDED.status,
    modify_time = now(),
    modifier = 'SYSTEM';

-- ============================================================
-- 种子数据 - 权限 (每个资源对应 RW 权限，ID 连续)
-- ============================================================

INSERT INTO auth_privilege (id, name, resource_id, category, status, create_time, creator, modify_time, modifier, version) VALUES
(1,  'ROOT',           1,  'RW', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1),
(2,  '工程管理',        2,  'RW', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1),
(3,  '数据源管理',      3,  'RW', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1),
(4,  'FTP管理',        4,  'RW', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1),
(5,  '元数据管理',      5,  'RW', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1),
(6,  '权限申请',        6,  'RW', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1),
(7,  '权限管理',        7,  'RW', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1),
(8,  '在线设计',        8,  'RW', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1),
(9,  '脚本部署',        9,  'RW', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1),
(10, '数据血缘',        10, 'RW', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1),
(11, '数据溯源',        11, 'RW', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1),
(12, '批处理任务管理',  12, 'RW', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1),
(13, '流处理任务管理',  13, 'RW', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1),
(14, '任务子进程管理',  14, 'RW', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1),
(15, '字典管理',        15, 'RW', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1),
(16, '提示词管理',      16, 'RW', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1),
(17, '配置中心',        17, 'RW', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1),
(18, '用户管理',        18, 'RW', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1)
ON CONFLICT (id) DO UPDATE SET
    name = EXCLUDED.name,
    resource_id = EXCLUDED.resource_id,
    category = EXCLUDED.category,
    status = EXCLUDED.status,
    modify_time = now(),
    modifier = 'SYSTEM';

-- ============================================================
-- 种子数据 - 管理员用户 + 权限映射
-- ============================================================

-- 管理员 (password: 123456)
INSERT INTO auth_user (id, name, email, password, status, create_time, creator, modify_time, modifier, version)
VALUES (1, '管理员', 'admin@nxin.online', '$2a$10$rAcUf.KVbkE/AF.N7ziuXeZJomHCweHLu4MpkwESb6cPEXjRa1eyu', '1', now(), 'SYSTEM', now(), 'SYSTEM', 0)
ON CONFLICT (id) DO NOTHING;

-- 管理员拥有全部权限（不显式指定 id，由 BIGSERIAL 自动分配，避免重复导入时主键冲突）
INSERT INTO auth_user_privilege (user_id, privilege_id)
SELECT 1, id FROM auth_privilege
WHERE NOT EXISTS (SELECT 1 FROM auth_user_privilege WHERE user_id = 1 AND privilege_id = auth_privilege.id);

-- ============================================================
-- 种子数据 - 字典
-- ============================================================

INSERT INTO basic_dictionary (id, code, name, status, create_time, creator, modify_time, modifier, version) VALUES
(1, 'DATASOURCE', '数据源', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1),
(2, 'FTP', 'FTP服务器类型', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1),
(3, 'FTP-PROXY', 'FTP代理类型', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1)
ON CONFLICT (id) DO NOTHING;

INSERT INTO basic_dictionary_item (id, dictionary_id, name, value, status, create_time, creator, modify_time, modifier, version) VALUES
(4, 1, 'mysql', 'MYSQL', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1),
(5, 1, 'postgresql', 'POSTGRESQL', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1),
(6, 1, 'oracle', 'ORACLE', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1),
(7, 2, 'FTP', 'FTP', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1),
(8, 2, 'SFTP', 'SFTP', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1),
(9, 3, 'HTTP', 'HTTP', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1),
(10, 3, 'SOCKS5', 'SOCKS5', '1', now(), 'SYSTEM', now(), 'SYSTEM', 1)
ON CONFLICT (id) DO NOTHING;

-- ============================================================
-- 种子数据 - AI 模型配置 (sys_config)
-- 代码中通过 sysConfigService.get("ai.*") 读取，缺省时回退到 application.yml
-- ============================================================

INSERT INTO sys_config (config_key, config_value, name, description, status, creator, modifier, create_time, modify_time) VALUES
-- LLM 对话模型 (AiModelClient 读取，被 14 个 AI Service 注入)
('ai.model.base-url',      'https://api.deepseek.com', 'LLM API 基地址',     'OpenAI 兼容接口地址',               '1', 'SYSTEM', 'SYSTEM', now(), now()),
('ai.model.api-key',       '',                         'LLM API 密钥',       '留空则使用 application.yml 中的配置', '1', 'SYSTEM', 'SYSTEM', now(), now()),
('ai.model.model',         'deepseek-chat',            'LLM 模型名称',       '如 deepseek-chat、qwen-plus 等',     '1', 'SYSTEM', 'SYSTEM', now(), now()),
('ai.model.max-tokens',    '4096',                     'LLM 最大输出 token',  '单次请求最大生成 token 数',           '1', 'SYSTEM', 'SYSTEM', now(), now()),
('ai.model.temperature',   '0.7',                      'LLM 生成温度',        '0-2，越高越随机',                     '1', 'SYSTEM', 'SYSTEM', now(), now()),
('ai.model.timeout',       '120',                      'LLM 请求超时(秒)',    'HTTP 请求超时时间',                   '1', 'SYSTEM', 'SYSTEM', now(), now()),
('ai.model.max-tokens',    '4096',                     'LLM 最大输出 token',  '单次请求最大生成 token 数',           '1', 'SYSTEM', 'SYSTEM', now(), now()),
('ai.model.temperature',   '0.7',                      'LLM 生成温度',        '0-2，越高越随机',                     '1', 'SYSTEM', 'SYSTEM', now(), now()),
('ai.model.timeout',       '120',                      'LLM 请求超时(秒)',    'HTTP 请求超时时间',                   '1', 'SYSTEM', 'SYSTEM', now(), now()),
-- 默认使用 Ollama 本地 bge-m3 模型 (1024 维)
('ai.vector.embedding.base-url',  'http://localhost:11434/v1', '向量模型基地址',  'Ollama OpenAI 兼容端点',        '1', 'SYSTEM', 'SYSTEM', now(), now()),
('ai.vector.embedding.api-key',   'ollama',                   '向量模型密钥',    'Ollama 不校验，填任意非空值',    '1', 'SYSTEM', 'SYSTEM', now(), now()),
('ai.vector.embedding.model',     'bge-m3',                   '向量模型名称',    'Ollama bge-m3 (1024 维)',       '1', 'SYSTEM', 'SYSTEM', now(), now()),
('ai.vector.embedding.timeout',   '60',                       '向量模型超时(秒)', 'Embedding 请求超时',            '1', 'SYSTEM', 'SYSTEM', now(), now()),
('ai.vector.batch-size',          '1',  '向量批量大小',    '单次 embedding 请求的文档数',         '1', 'SYSTEM', 'SYSTEM', now(), now()),
('ai.vector.table-recall-top-k',  '1',  '向量召回 TopK',   '表元数据向量召回数量',               '1', 'SYSTEM', 'SYSTEM', now(), now())
ON CONFLICT (config_key) DO NOTHING;

-- ============================================================
-- 重置 PostgreSQL 序列
-- ============================================================
SELECT setval('auth_user_id_seq', COALESCE((SELECT MAX(id) FROM auth_user), 1));
SELECT setval('auth_resource_id_seq', COALESCE((SELECT MAX(id) FROM auth_resource), 1));
SELECT setval('auth_privilege_id_seq', COALESCE((SELECT MAX(id) FROM auth_privilege), 1));
SELECT setval('auth_user_privilege_id_seq', COALESCE((SELECT MAX(id) FROM auth_user_privilege), 1));
SELECT setval('auth_apply_id_seq', COALESCE((SELECT MAX(id) FROM auth_apply), 1));
SELECT setval('auth_log_id_seq', COALESCE((SELECT MAX(id) FROM auth_log), 1));
SELECT setval('auth_login_log_id_seq', COALESCE((SELECT MAX(id) FROM auth_login_log), 1));
SELECT setval('basic_project_id_seq', COALESCE((SELECT MAX(id) FROM basic_project), 1));
SELECT setval('basic_dictionary_id_seq', COALESCE((SELECT MAX(id) FROM basic_dictionary), 1));
SELECT setval('basic_dictionary_item_id_seq', COALESCE((SELECT MAX(id) FROM basic_dictionary_item), 1));
