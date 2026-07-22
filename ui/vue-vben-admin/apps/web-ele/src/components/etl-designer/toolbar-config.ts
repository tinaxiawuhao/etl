/**
 * ETL Designer — 工具栏/组件面板配置
 *
 * 定义组件面板的分类和可用步骤类型。
 * 从旧项目 Constant.js 的 ETL_TOOLBAR 迁移而来。
 * 每个 ToolbarItem 的 type 必须与 component-registry.ts 中的 key 一致。
 */

import type { ToolbarConfig } from './types';

const IMG = '/images/etl';

/**
 * Transform（转换）类型的步骤面板配置
 */
const transformToolbar: ToolbarConfig['transform'] = {
  stepInput: [
    { icon: `${IMG}/TIP.svg`, name: '表输入', type: 'TableInputMeta' },
    { icon: `${IMG}/REST.svg`, name: 'HTTP输入', type: 'HttpInputMeta' },
    { icon: `${IMG}/TFI.svg`, name: '文本文件输入', type: 'TextFileInputMeta' },
    { icon: `${IMG}/TFI.svg`, name: '固定宽度输入', type: 'FixedInputMeta' },
    { icon: `${IMG}/XLI.svg`, name: 'XML 输入', type: 'XmlInputMeta' },
    { icon: `${IMG}/MongoDB.svg`, name: 'MongoDB 输入', type: 'MongoDbInputMeta' },
    { icon: `${IMG}/GNR.svg`, name: '自定义常量数据', type: 'DataGridMeta' },
    { icon: `${IMG}/GEN.svg`, name: '生成记录', type: 'RowGeneratorMeta' },
    { icon: `${IMG}/JSI.svg`, name: 'JSON 输入', type: 'JsonInputMeta' },
    { icon: `${IMG}/TFI.svg`, name: 'CSV 文件输入', type: 'CsvInputMeta' },
    {
      icon: `${IMG}/TFI.svg`,
      name: 'GZIP CSV 输入',
      type: 'ParGzipCsvInputMeta',
    },
    { icon: `${IMG}/XLI.svg`, name: 'Excel 输入', type: 'ExcelInputMeta' },
    { icon: `${IMG}/RVA.svg`, name: '生成随机数', type: 'RandomValueMeta' },
  ],
  stepOutput: [
    { icon: `${IMG}/Delete.svg`, name: '表删除', type: 'DeleteMeta' },
    { icon: `${IMG}/REST.svg`, name: 'HTTP输出', type: 'HttpOutputMeta' },
    { icon: `${IMG}/JSO.svg`, name: 'XML 输出', type: 'XMLOutputMeta' },
    { icon: `${IMG}/SQL.svg`, name: 'SQL 文件输出', type: 'SQLFileOutputMeta' },
    { icon: `${IMG}/INU.svg`, name: '插入/更新', type: 'InsertUpdateMeta' },
    { icon: `${IMG}/UPD.svg`, name: '表更新', type: 'UpdateMeta' },
    { icon: `${IMG}/TOP.svg`, name: '表输出', type: 'TableOutputMeta' },
    { icon: `${IMG}/JSO.svg`, name: 'JSON 输出', type: 'JsonOutputMeta' },
    {
      icon: `${IMG}/ESB.svg`,
      name: 'ES 批量插入',
      type: 'ElasticSearchBulkMeta',
    },
    {
      icon: `${IMG}/XWS.svg`,
      name: 'Excel  writer',
      type: 'ExcelWriterStepMeta',
    },
    {
      icon: `${IMG}/TFO.svg`,
      name: '文本文件输出',
      type: 'TextFileOutputMeta',
    },
    {
      icon: `${IMG}/SAM.svg`,
      name: '同步后合并',
      type: 'SynchronizeAfterMergeMeta',
    },
    {
      icon: `${IMG}/MongoDB.svg`,
      name: 'MongoDB 输出',
      type: 'MongodbOutputMeta',
    },
  ],
  stepConvert: [
    { icon: `${IMG}/VMAP.svg`, name: '值映射', type: 'ValueMapperMeta' },
    {
      icon: `${IMG}/SFtR.svg`,
      name: '列拆分为行',
      type: 'SplitFieldToRowsMeta',
    },
    { icon: `${IMG}/UNP.svg`, name: '列转行', type: 'DenormaliserMeta' },
    { icon: `${IMG}/SRC.svg`, name: '字符串剪切', type: 'StringCutMeta' },
    { icon: `${IMG}/UNQ.svg`, name: '去除重复记录', type: 'UniqueRowsMeta' },
    {
      icon: `${IMG}/URH.svg`,
      name: 'HashSet 去重',
      type: 'UniqueRowsByHashSetMeta',
    },
    { icon: `${IMG}/CST.svg`, name: '添加常量', type: 'ConstantMeta' },
    { icon: `${IMG}/SEL.svg`, name: '字段选择', type: 'SelectValuesMeta' },
    { icon: `${IMG}/RST.svg`, name: '字符串替换', type: 'ReplaceStringMeta' },
    { icon: `${IMG}/SPL.svg`, name: '拆分字段', type: 'FieldSplitterMeta' },
    { icon: `${IMG}/FLA.svg`, name: '行扁平化', type: 'FlattenerMeta' },
    { icon: `${IMG}/NRM.svg`, name: '行转列', type: 'NormaliserMeta' },
    { icon: `${IMG}/SRT.svg`, name: '记录排序', type: 'SortRowsMeta' },
    { icon: `${IMG}/GRP.svg`, name: '分组', type: 'GroupByMeta' },
    { icon: `${IMG}/CLC.svg`, name: '计算器', type: 'CalculatorMeta' },
    { icon: `${IMG}/SVF.svg`, name: '设置变量值', type: 'SetValueFieldMeta' },
    {
      icon: `${IMG}/ConcatFields.svg`,
      name: '合并字段',
      type: 'ConcatFieldsMeta',
    },
    { icon: `${IMG}/CST.svg`, name: '数据校验器', type: 'ValidatorMeta' },
    { icon: `${IMG}/CST.svg`, name: '空值替换', type: 'NullIfMeta' },
    { icon: `${IMG}/CLC.svg`, name: '公式计算', type: 'FormulaMeta' },
    { icon: `${IMG}/CST.svg`, name: '模糊匹配', type: 'FuzzyMatchMeta' },
    { icon: `${IMG}/RST.svg`, name: '正则评估', type: 'RegexEvalMeta' },
    { icon: `${IMG}/CST.svg`, name: '校验和', type: 'CheckSumMeta' },
  ],
  stepProcess: [
    { icon: `${IMG}/SWC.svg`, name: 'Switch/Case', type: 'SwitchCaseMeta' },
    { icon: `${IMG}/DUM.svg`, name: '空操作', type: 'DummyTransMeta' },
    { icon: `${IMG}/MAIL.svg`, name: '发送邮件', type: 'MailMeta' },
    { icon: `${IMG}/EMS.svg`, name: '检测空流', type: 'DetectEmptyStreamMeta' },
    { icon: `${IMG}/DLR.svg`, name: '检测最后一行', type: 'DetectLastRowMeta' },
    { icon: `${IMG}/WTL.svg`, name: '写日志', type: 'WriteToLogMeta' },
    { icon: `${IMG}/FLT.svg`, name: '过滤记录', type: 'FilterRowsMeta' },
    {
      icon: `${IMG}/WFS.svg`,
      name: '阻塞直到步骤完成',
      type: 'BlockUntilStepsFinishMeta',
    },
  ],
  stepScript: [
    {
      icon: `${IMG}/janino.svg`,
      name: 'Java 类',
      type: 'UserDefinedJavaClassMeta',
    },
    { icon: `${IMG}/SCR_mod.svg`, name: 'JavaScript', type: 'JavaScriptMeta' },
    { icon: `${IMG}/SQL.svg`, name: '执行 SQL', type: 'ExecSQLMeta' },
    { icon: `${IMG}/SVA.svg`, name: '设置变量', type: 'SetVariableMeta' },
    { icon: `${IMG}/GVA.svg`, name: '获取变量', type: 'GetVariableMeta' },
    {
      icon: `${IMG}/FRM.svg`,
      name: '从结果获取记录',
      type: 'RowsFromResultMeta',
    },
    {
      icon: `${IMG}/RGE.svg`,
      name: '复制记录到结果',
      type: 'RowsToResultMeta',
    },
  ],
  stepLookup: [
    { icon: `${IMG}/DLU.svg`, name: '数据库查询', type: 'DatabaseLookupMeta' },
    { icon: `${IMG}/SLU.svg`, name: '流查找', type: 'StreamLookupMeta' },
    { icon: `${IMG}/DBJ.svg`, name: '数据库连接', type: 'DatabaseJoinMeta' },
    { icon: `${IMG}/REST.svg`, name: 'REST 客户端', type: 'RestMeta' },
  ],
  stepConnect: [
    { icon: `${IMG}/APP.svg`, name: '追加流', type: 'AppendMeta' },
    { icon: `${IMG}/SMG.svg`, name: '排序合并', type: 'SortedMergeMeta' },
    {
      icon: `${IMG}/MJOIN.svg`,
      name: 'JOIN合并',
      type: 'MergeJoinMeta',
    },
    {
      icon: `${IMG}/MJOINS.svg`,
      name: '多JOIN合并',
      type: 'MultiMergeJoinMeta',
    },
    { icon: `${IMG}/MRG.svg`, name: '记录集合并', type: 'MergeRowsMeta' },
    { icon: `${IMG}/JRW.svg`, name: '笛卡尔积', type: 'JoinRowsMeta' },
  ],
  streaming: [
    {
      icon: `${IMG}/get-records-from-stream.svg`,
      name: '从流获取记录',
      type: 'RecordsFromStreamMeta',
    },
    {
      icon: `${IMG}/KafkaProducerOutput.svg`,
      name: 'Kafka 生产者',
      type: 'KafkaProducerOutputMeta',
    },
    {
      icon: `${IMG}/KafkaConsumerInput.svg`,
      name: 'Kafka 消费者',
      type: 'KafkaConsumerInputMeta',
    },
    { icon: `${IMG}/JMSP.svg`, name: 'JMS 生产者', type: 'JmsProducerMeta' },
    { icon: `${IMG}/JMSC.svg`, name: 'JMS 消费者', type: 'JmsConsumerMeta' },
  ],
  stepWarehouse: [
    {
      icon: `${IMG}/DIM.svg`,
      name: '维度查询/更新',
      type: 'DimensionLookupMeta',
    },
    {
      icon: `${IMG}/CMB.svg`,
      name: '组合查询/更新',
      type: 'CombinationLookupMeta',
    },
  ],
};

/**
 * Job（作业）类型的步骤面板配置
 */
const jobToolbar: ToolbarConfig['job'] = {
  entryCommon: [
    {
      icon: `${IMG}/STR.svg`,
      name: '开始',
      type: 'JobEntrySpecial',
    },
    { icon: `${IMG}/TRN.svg`, name: '转换', type: 'JobEntryTrans' },
    { icon: `${IMG}/SUC.svg`, name: '成功', type: 'JobEntrySuccess' },
    { icon: `${IMG}/DUM.svg`, name: '空操作', type: 'JobEntryDummy' },
    { icon: `${IMG}/SVA.svg`, name: '设置变量', type: 'JobEntrySetVariables' },
    { icon: `${IMG}/JOB.svg`, name: '作业', type: 'JobEntryJob' },
  ],
  entryScript: [
    { icon: `${IMG}/SCR_mod.svg`, name: '脚本', type: 'JobEntryEval' },
  ],
  conditionShell: [
    {
      icon: `${IMG}/sScript.svg`,
      name: '条件判断',
      type: 'JobEntrySimpleEval',
    },
  ],
  fileTransfer: [
    { icon: `${IMG}/FTPD.svg`, name: 'FTP 上传', type: 'JobEntryFTPPUT' },
    { icon: `${IMG}/GFTP.svg`, name: 'FTP 下载', type: 'JobEntryFTP' },
    { icon: `${IMG}/PSFTP.svg`, name: 'SFTP 上传', type: 'JobEntrySFTPPUT' },
    { icon: `${IMG}/GSFTP.svg`, name: 'SFTP 下载', type: 'JobEntrySFTP' },
    { icon: `${IMG}/MAIL.svg`, name: '发送邮件', type: 'JobEntryMail' },
  ],
};

/** 完整的工具栏配置 */
export const toolbarConfig: ToolbarConfig = {
  job: jobToolbar,
  transform: transformToolbar,
};

/** 分类名称映射（中文） */
export const CATEGORY_NAMES: Record<string, string> = {
  // Transform
  stepInput: '输入',
  stepOutput: '输出',
  stepConvert: '转换',
  stepProcess: '流程',
  stepScript: '脚本',
  stepLookup: '查询',
  stepConnect: '连接',
  streaming: '流处理',
  stepWarehouse: '数据仓库',
  // Job
  entryCommon: '通用',
  entryScript: '脚本',
  conditionShell: '条件',
  fileTransfer: '文件传输',
};
