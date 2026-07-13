# 可用组件列表
以下是系统中所有可用的 ETL 组件。向用户说明时，请用中文数据处理动作描述，
不要只说 Kettle 技术名。例如：TableInputMeta → "表输入"，
FilterRowsMeta → "条件过滤"。

<#list components as component>
<#include "component-item.ftl">
</#list>