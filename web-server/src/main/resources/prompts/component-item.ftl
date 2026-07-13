## ${component.name!} (${component.componentType!})
- 分类: ${component.categoryName!}
- 类型: ${component.shellType!}
- 面向用户的说法: 请用普通数据语言说明这是一个什么数据处理动作，不要只说 Kettle 组件名。
<#if component.description?has_content>
- 描述: ${component.description}
</#if>
- 输入/输出: ${component.maxInput!}/${component.maxOutput!}
<#if component.properties?has_content>
- 属性配置:
<#list component.properties as prop>
<#include "component-property.ftl">
</#list>
</#if>
