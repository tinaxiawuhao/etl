<script lang="ts" setup>
import type { StepNode } from '../../types';

import { computed, ref, toRef } from 'vue';

import {
  ElButton,
  ElCheckbox,
  ElDropdown,
  ElDropdownItem,
  ElDropdownMenu,
  ElFormItem,
  ElInput,
  ElInputNumber,
  ElOption,
  ElSelect,
  ElTabPane,
  ElTable,
  ElTableColumn,
  ElTabs,
} from 'element-plus';

import {
  useFormHydration,
  useKettleOptions,
  useParallelCheck,
  useSourceFields,
} from '../../composables';

interface SelectRow {
  accuracy: number;
  lengthValue: number;
  source: string | null;
  target: string | null;
}

interface RemoveRow {
  source: string | null;
}

interface MetaDataRow {
  binary: string | null;
  category: string;
  currency: string | null;
  dateFormatLenient: string | null;
  decimal: string | null;
  encoding: string | null;
  formatValue: string | null;
  groupBy: string | null;
  lenientNumberConversion: string | null;
  lengthValue: number;
  locale: string | null;
  accuracy: number;
  source: string | null;
  target: string | null;
  timezone: string | null;
}

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    selects: [] as SelectRow[],
    removes: [] as RemoveRow[],
    metaData: [] as MetaDataRow[],
    sortByName: false,
    parallel: 1,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

const innerTab = ref('select');

const { values: categories } = useKettleOptions('value-meta.types');
const { values: formats } = useKettleOptions('conversion.formats');
const { values: binaries } = useKettleOptions('value-meta.storage-types');
const yesOrNo = ['Y', 'N'];

const dateLocales = [
  'ar_AE',
  'ar_JO',
  'ar_SY',
  'hr_HR',
  'fr_BE',
  'es_PA',
  'mt_MT',
  'es_VE',
  'bg',
  'zh_TW',
  'it',
  'ko',
  'uk',
  'lv',
  'da_DK',
  'es_PR',
  'vi_VN',
  'en_US',
  'sr_ME',
  'sv_SE',
  'es_BO',
  'en_SG',
  'ar_BH',
  'pt',
  'ar_SA',
  'sk',
  'ar_YE',
  'hi_IN',
  'ga',
  'en_MT',
  'fi_FI',
  'et',
  'sv',
  'cs',
  'sr_BA_#Latn',
  'el',
  'uk_UA',
  'hu',
  'fr_CH',
  'in',
  'es_AR',
  'ar_EG',
  'ja_JP_JP_#u-ca-japanese',
  'es_SV',
  'pt_BR',
  'be',
  'is_IS',
  'cs_CZ',
  'es',
  'pl_PL',
  'tr',
  'ca_ES',
  'sr_CS',
  'ms_MY',
  'hr',
  'lt',
  'es_ES',
  'es_CO',
  'bg_BG',
  'sq',
  'fr',
  'ja',
  'sr_BA',
  'is',
  'es_PY',
  'de',
  'es_EC',
  'es_US',
  'ar_SD',
  'en',
  'ro_RO',
  'en_PH',
  'ca',
  'ar_TN',
  'sr_ME_#Latn',
  'es_GT',
  'sl',
  'ko_KR',
  'el_CY',
  'es_MX',
  'ru_RU',
  'es_HN',
  'zh_HK',
  'no_NO_NY',
  'hu_HU',
  'th_TH',
  'ar_IQ',
  'es_CL',
  'fi',
  'ar_MA',
  'ga_IE',
  'mk',
  'tr_TR',
  'et_EE',
  'ar_QA',
  'sr__#Latn',
  'pt_PT',
  'fr_LU',
  'ar_OM',
  'th',
  'sq_AL',
  'es_DO',
  'es_CU',
  'ar',
  'ru',
  'en_NZ',
  'sr_RS',
  'de_CH',
  'es_UY',
  'ms',
  'el_GR',
  'iw_IL',
  'en_ZA',
  'th_TH_TH_#u-nu-thai',
  'hi',
  'fr_FR',
  'de_AT',
  'nl',
  'no_NO',
  'en_AU',
  'vi',
  'nl_NL',
  'fr_CA',
  'lv_LV',
  'de_LU',
  'es_CR',
  'ar_KW',
  'sr',
  'ar_LY',
  'mt',
  'it_CH',
  'da',
  'de_DE',
  'ar_DZ',
  'sk_SK',
  'lt_LT',
  'it_IT',
  'en_IE',
  'zh_SG',
  'ro',
  'en_CA',
  'nl_BE',
  'no',
  'pl',
  'zh_CN',
  'ja_JP',
  'de_GR',
  'sr_RS_#Latn',
  'iw',
  'en_IN',
  'ar_LB',
  'es_NI',
  'zh',
  'mk_MK',
  'be_BY',
  'sl_SI',
  'es_PE',
  'in_ID',
  'en_GB',
];

const timezones = [
  'Africa/Abidjan',
  'Africa/Accra',
  'Africa/Addis_Ababa',
  'Africa/Algiers',
  'Africa/Asmara',
  'Africa/Bamako',
  'Africa/Bangui',
  'Africa/Banjul',
  'Africa/Bissau',
  'Africa/Blantyre',
  'Africa/Brazzaville',
  'Africa/Bujumbura',
  'Africa/Cairo',
  'Africa/Casablanca',
  'Africa/Ceuta',
  'Africa/Conakry',
  'Africa/Dakar',
  'Africa/Dar_es_Salaam',
  'Africa/Djibouti',
  'Africa/Douala',
  'Africa/El_Aaiun',
  'Africa/Freetown',
  'Africa/Gaborone',
  'Africa/Harare',
  'Africa/Johannesburg',
  'Africa/Juba',
  'Africa/Kampala',
  'Africa/Khartoum',
  'Africa/Kigali',
  'Africa/Kinshasa',
  'Africa/Lagos',
  'Africa/Libreville',
  'Africa/Lome',
  'Africa/Luanda',
  'Africa/Lubumbashi',
  'Africa/Lusaka',
  'Africa/Malabo',
  'Africa/Maputo',
  'Africa/Maseru',
  'Africa/Mbabane',
  'Africa/Mogadishu',
  'Africa/Monrovia',
  'Africa/Nairobi',
  'Africa/Ndjamena',
  'Africa/Niamey',
  'Africa/Nouakchott',
  'Africa/Ouagadougou',
  'Africa/Porto-Novo',
  'Africa/Sao_Tome',
  'Africa/Tripoli',
  'Africa/Tunis',
  'Africa/Windhoek',
  'America/Adak',
  'America/Anchorage',
  'America/Anguilla',
  'America/Antigua',
  'America/Araguaina',
  'America/Argentina/Buenos_Aires',
  'America/Argentina/Catamarca',
  'America/Argentina/Cordoba',
  'America/Argentina/Jujuy',
  'America/Argentina/La_Rioja',
  'America/Argentina/Mendoza',
  'America/Argentina/Rio_Gallegos',
  'America/Argentina/Salta',
  'America/Argentina/San_Juan',
  'America/Argentina/San_Luis',
  'America/Argentina/Tucuman',
  'America/Argentina/Ushuaia',
  'America/Aruba',
  'America/Asuncion',
  'America/Atikokan',
  'America/Bahia',
  'America/Bahia_Banderas',
  'America/Barbados',
  'America/Belem',
  'America/Belize',
  'America/Blanc-Sablon',
  'America/Boa_Vista',
  'America/Bogota',
  'America/Boise',
  'America/Buenos_Aires',
  'America/Cambridge_Bay',
  'America/Campo_Grande',
  'America/Cancun',
  'America/Caracas',
  'America/Catamarca',
  'America/Cayenne',
  'America/Cayman',
  'America/Chicago',
  'America/Chihuahua',
  'America/Costa_Rica',
  'America/Creston',
  'America/Cuiaba',
  'America/Curacao',
  'America/Danmarkshavn',
  'America/Dawson',
  'America/Dawson_Creek',
  'America/Denver',
  'America/Detroit',
  'America/Dominica',
  'America/Edmonton',
  'America/Eirunepe',
  'America/El_Salvador',
  'America/Fort_Nelson',
  'America/Fortaleza',
  'America/Glace_Bay',
  'America/Godthab',
  'America/Goose_Bay',
  'America/Grand_Turk',
  'America/Grenada',
  'America/Guadeloupe',
  'America/Guatemala',
  'America/Guayaquil',
  'America/Guyana',
  'America/Halifax',
  'America/Havana',
  'America/Hermosillo',
  'America/Indiana/Indianapolis',
  'America/Indiana/Knox',
  'America/Indiana/Marengo',
  'America/Indiana/Petersburg',
  'America/Indiana/Tell_City',
  'America/Indiana/Vevay',
  'America/Indiana/Vincennes',
  'America/Indiana/Winamac',
  'America/Indianapolis',
  'America/Inuvik',
  'America/Iqaluit',
  'America/Jamaica',
  'America/Jujuy',
  'America/Juneau',
  'America/Kentucky/Louisville',
  'America/Kentucky/Monticello',
  'America/Knox_IN',
  'America/Kralendijk',
  'America/La_Paz',
  'America/Lima',
  'America/Los_Angeles',
  'America/Louisville',
  'America/Lower_Princes',
  'America/Maceio',
  'America/Managua',
  'America/Manaus',
  'America/Marigot',
  'America/Martinique',
  'America/Matamoros',
  'America/Mazatlan',
  'America/Mendoza',
  'America/Menominee',
  'America/Merida',
  'America/Metlakatla',
  'America/Mexico_City',
  'America/Miquelon',
  'America/Moncton',
  'America/Monterrey',
  'America/Montevideo',
  'America/Montreal',
  'America/Montserrat',
  'America/Nassau',
  'America/New_York',
  'America/Nipigon',
  'America/Nome',
  'America/Noronha',
  'America/North_Dakota/Beulah',
  'America/North_Dakota/Center',
  'America/North_Dakota/New_Salem',
  'America/Ojinaga',
  'America/Panama',
  'America/Pangnirtung',
  'America/Paramaribo',
  'America/Phoenix',
  'America/Port-au-Prince',
  'America/Port_of_Spain',
  'America/Porto_Acre',
  'America/Porto_Velho',
  'America/Puerto_Rico',
  'America/Punta_Arenas',
  'America/Rainy_River',
  'America/Rankin_Inlet',
  'America/Recife',
  'America/Regina',
  'America/Resolute',
  'America/Rio_Branco',
  'America/Rosario',
  'America/Santa_Isabel',
  'America/Santarem',
  'America/Santiago',
  'America/Santo_Domingo',
  'America/Sao_Paulo',
  'America/Scoresbysund',
  'America/Sitka',
  'America/St_Barthelemy',
  'America/St_Johns',
  'America/St_Kitts',
  'America/St_Lucia',
  'America/St_Thomas',
  'America/St_Vincent',
  'America/Swift_Current',
  'America/Tegucigalpa',
  'America/Thule',
  'America/Thunder_Bay',
  'America/Tijuana',
  'America/Toronto',
  'America/Tortola',
  'America/Vancouver',
  'America/Virgin',
  'America/Whitehorse',
  'America/Winnipeg',
  'America/Yakutat',
  'America/Yellowknife',
  'Asia/Shanghai',
  'Asia/Tokyo',
  'Asia/Hong_Kong',
  'Asia/Singapore',
  'Asia/Taipei',
  'Asia/Seoul',
  'Asia/Kolkata',
  'Asia/Dubai',
  'Asia/Karachi',
  'Asia/Bangkok',
  'Asia/Jakarta',
  'Asia/Manila',
  'Asia/Kuala_Lumpur',
  'Europe/London',
  'Europe/Paris',
  'Europe/Berlin',
  'Europe/Moscow',
  'Europe/Rome',
  'Europe/Madrid',
  'Europe/Amsterdam',
  'Europe/Athens',
  'Europe/Brussels',
  'Europe/Zurich',
  'Europe/Stockholm',
  'Europe/Oslo',
  'Europe/Helsinki',
  'Europe/Warsaw',
  'Europe/Prague',
  'Europe/Vienna',
  'Pacific/Auckland',
  'Pacific/Fiji',
  'Pacific/Guam',
  'US/Eastern',
  'US/Central',
  'US/Mountain',
  'US/Pacific',
  'US/Hawaii',
  'US/Alaska',
  'UTC',
  'GMT',
];

const encodings = [
  'Big5',
  'Big5-HKSCS',
  'CESU-8',
  'EUC-JP',
  'EUC-KR',
  'GB18030',
  'GB2312',
  'GBK',
  'IBM-Thai',
  'IBM00858',
  'IBM01140',
  'IBM01141',
  'IBM01142',
  'IBM01143',
  'IBM01144',
  'IBM01145',
  'IBM01146',
  'IBM01147',
  'IBM01148',
  'IBM01149',
  'IBM037',
  'IBM1026',
  'IBM1047',
  'IBM273',
  'IBM277',
  'IBM278',
  'IBM280',
  'IBM284',
  'IBM285',
  'IBM290',
  'IBM297',
  'IBM420',
  'IBM424',
  'IBM437',
  'IBM500',
  'IBM775',
  'IBM850',
  'IBM852',
  'IBM855',
  'IBM857',
  'IBM860',
  'IBM861',
  'IBM862',
  'IBM863',
  'IBM864',
  'IBM865',
  'IBM866',
  'IBM868',
  'IBM869',
  'IBM870',
  'IBM871',
  'IBM918',
  'ISO-2022-CN',
  'ISO-2022-JP',
  'ISO-2022-JP-2',
  'ISO-2022-KR',
  'ISO-8859-1',
  'ISO-8859-13',
  'ISO-8859-15',
  'ISO-8859-2',
  'ISO-8859-3',
  'ISO-8859-4',
  'ISO-8859-5',
  'ISO-8859-6',
  'ISO-8859-7',
  'ISO-8859-8',
  'ISO-8859-9',
  'JIS_X0201',
  'JIS_X0212-1990',
  'KOI8-R',
  'KOI8-U',
  'Shift_JIS',
  'TIS-620',
  'US-ASCII',
  'UTF-16',
  'UTF-16BE',
  'UTF-16LE',
  'UTF-32',
  'UTF-32BE',
  'UTF-32LE',
  'UTF-8',
  'windows-1250',
  'windows-1251',
  'windows-1252',
  'windows-1253',
  'windows-1254',
  'windows-1255',
  'windows-1256',
  'windows-1257',
  'windows-1258',
  'windows-31j',
  'x-mswin-936',
  'x-PCK',
];

const localeSearch = ref('');
const timezoneSearch = ref('');
const encodingSearch = ref('');

const filteredLocales = computed(() => {
  const needle = localeSearch.value.toLowerCase();
  return needle
    ? dateLocales.filter((v) => v.toLowerCase().includes(needle))
    : dateLocales;
});

const filteredTimezones = computed(() => {
  const needle = timezoneSearch.value.toLowerCase();
  return needle
    ? timezones.filter((v) => v.toLowerCase().includes(needle))
    : timezones;
});

const filteredEncodings = computed(() => {
  const needle = encodingSearch.value.toLowerCase();
  return needle
    ? encodings.filter((v) => v.toLowerCase().includes(needle))
    : encodings;
});

/** Candidate fields for select tab — always from upstream sourceFields */
const sourceFieldsForSelect = computed(() => sourceFields.value);

/** Candidate fields for remove tab — always from upstream sourceFields */
const sourceFieldsForRemove = computed(() => sourceFields.value);

/** Candidate fields for metadata tab — always from upstream sourceFields */
const sourceFieldsForMetadata = computed(() => sourceFields.value);

// ── Select operations ──────────────────────────────────────────────────────

function addSelect() {
  form.selects.push({
    source: null,
    target: null,
    lengthValue: -1,
    accuracy: -1,
  });
}

function appendDiffSelect() {
  const existing = new Set(form.selects.map((s) => s.source));
  for (const field of sourceFieldsForSelect.value) {
    if (!existing.has(field)) {
      form.selects.push({
        source: field,
        target: null,
        lengthValue: -1,
        accuracy: -1,
      });
    }
  }
}

function addAllSelect() {
  for (const field of sourceFieldsForSelect.value) {
    form.selects.push({
      source: field,
      target: null,
      lengthValue: -1,
      accuracy: -1,
    });
  }
}

function clearAndAddSelect() {
  form.selects = [];
  addAllSelect();
}

function deleteSelect(index: number) {
  form.selects.splice(index, 1);
}

// ── Remove operations ──────────────────────────────────────────────────────

function addRemove() {
  form.removes.push({ source: null });
}

function appendDiffRemove() {
  const existing = new Set(form.removes.map((r) => r.source));
  for (const field of sourceFieldsForRemove.value) {
    if (!existing.has(field)) {
      form.removes.push({ source: field });
    }
  }
}

function addAllRemove() {
  for (const field of sourceFieldsForRemove.value) {
    form.removes.push({ source: field });
  }
}

function clearAndAddRemove() {
  form.removes = [];
  addAllRemove();
}

function deleteRemove(index: number) {
  form.removes.splice(index, 1);
}

// ── MetaData operations ────────────────────────────────────────────────────

function createEmptyMetaDataRow(source: string | null = null): MetaDataRow {
  return {
    source,
    target: null,
    category: 'String',
    lengthValue: -1,
    accuracy: -1,
    binary: null,
    formatValue: null,
    dateFormatLenient: null,
    locale: null,
    timezone: null,
    lenientNumberConversion: null,
    encoding: null,
    decimal: null,
    groupBy: null,
    currency: null,
  };
}

function addMetaData() {
  form.metaData.push(createEmptyMetaDataRow());
}

function appendDiffMetaData() {
  const existing = new Set(form.metaData.map((m) => m.source));
  for (const field of sourceFieldsForMetadata.value) {
    if (!existing.has(field)) {
      form.metaData.push(createEmptyMetaDataRow(field));
    }
  }
}

function addAllMetaData() {
  for (const field of sourceFieldsForMetadata.value) {
    form.metaData.push(createEmptyMetaDataRow(field));
  }
}

function clearAndAddMetaData() {
  form.metaData = [];
  addAllMetaData();
}

function deleteMetaData(index: number) {
  form.metaData.splice(index, 1);
}

// ── Submit ─────────────────────────────────────────────────────────────────

function submitForm() {
  return {
    state: true,
    mxCellProperties: { ...form },
  };
}

defineExpose({ submitForm });
</script>

<template>
  <ElFormItem label="名称">
    <ElInput v-model="form.name" placeholder="请输入名称" />
  </ElFormItem>

  <ElTabs v-model="innerTab" class="inner-tabs">
    <!-- ── Select Fields Tab ─────────────────────────────────────── -->
    <ElTabPane label="字段列表" name="select">
      <div class="mb-2 flex justify-end">
        <ElDropdown split-button type="primary" @click="addSelect" size="small">
          添加
          <template #dropdown>
            <ElDropdownMenu>
              <ElDropdownItem @click="appendDiffSelect">
                追加差异
              </ElDropdownItem>
              <ElDropdownItem @click="addAllSelect"> 添加全部 </ElDropdownItem>
              <ElDropdownItem @click="clearAndAddSelect">
                清除并添加
              </ElDropdownItem>
            </ElDropdownMenu>
          </template>
        </ElDropdown>
      </div>

      <ElTable :data="form.selects" border max-height="400" stripe>
        <ElTableColumn label="操作" width="70">
          <template #default="{ $index }">
            <ElButton
              link
              size="small"
              type="danger"
              @click="deleteSelect($index)"
            >
              删除
            </ElButton>
          </template>
        </ElTableColumn>
        <ElTableColumn label="源字段" min-width="120">
          <template #default="{ row }">
            <ElSelect
              v-model="row.source"
              allow-create
              class="w-full"
              filterable
              placeholder="选择字段"
              size="small"
            >
              <ElOption
                v-for="field in sourceFieldsForSelect"
                :key="field"
                :label="field"
                :value="field"
              />
            </ElSelect>
          </template>
        </ElTableColumn>
        <ElTableColumn label="重命名" min-width="120">
          <template #default="{ row }">
            <ElInput v-model="row.target" placeholder="新名称" size="small" />
          </template>
        </ElTableColumn>
        <ElTableColumn label="长度" width="100">
          <template #default="{ row }">
            <ElInputNumber
              v-model="row.lengthValue"
              controls-position="right"
              size="small"
            />
          </template>
        </ElTableColumn>
        <ElTableColumn label="精度" width="100">
          <template #default="{ row }">
            <ElInputNumber
              v-model="row.accuracy"
              controls-position="right"
              size="small"
            />
          </template>
        </ElTableColumn>
      </ElTable>

      <div class="mt-3">
        <ElCheckbox v-model="form.sortByName"> 排序包含未指定字段 </ElCheckbox>
      </div>
    </ElTabPane>

    <!-- ── Remove Fields Tab ─────────────────────────────────────── -->
    <ElTabPane label="删除字段列表" name="remove">
      <div class="mb-2 flex justify-end">
        <ElDropdown split-button type="primary" @click="addRemove" size="small">
          添加
          <template #dropdown>
            <ElDropdownMenu>
              <ElDropdownItem @click="appendDiffRemove">
                追加差异
              </ElDropdownItem>
              <ElDropdownItem @click="addAllRemove"> 添加全部 </ElDropdownItem>
              <ElDropdownItem @click="clearAndAddRemove">
                清除并添加
              </ElDropdownItem>
            </ElDropdownMenu>
          </template>
        </ElDropdown>
      </div>

      <ElTable :data="form.removes" border max-height="400" stripe>
        <ElTableColumn label="操作" width="70">
          <template #default="{ $index }">
            <ElButton
              link
              size="small"
              type="danger"
              @click="deleteRemove($index)"
            >
              删除
            </ElButton>
          </template>
        </ElTableColumn>
        <ElTableColumn label="源字段" min-width="200">
          <template #default="{ row }">
            <ElSelect
              v-model="row.source"
              class="w-full"
              filterable
              placeholder="选择字段"
              size="small"
            >
              <ElOption
                v-for="field in sourceFieldsForRemove"
                :key="field"
                :label="field"
                :value="field"
              />
            </ElSelect>
          </template>
        </ElTableColumn>
      </ElTable>
    </ElTabPane>

    <!-- ── Metadata Tab ──────────────────────────────────────────── -->
    <ElTabPane label="元数据列表" name="metaData">
      <div class="mb-2 flex justify-end">
        <ElDropdown
          split-button
          type="primary"
          @click="addMetaData"
          size="small"
        >
          添加
          <template #dropdown>
            <ElDropdownMenu>
              <ElDropdownItem @click="appendDiffMetaData">
                追加差异
              </ElDropdownItem>
              <ElDropdownItem @click="addAllMetaData">
                添加全部
              </ElDropdownItem>
              <ElDropdownItem @click="clearAndAddMetaData">
                清除并添加
              </ElDropdownItem>
            </ElDropdownMenu>
          </template>
        </ElDropdown>
      </div>

      <ElTable :data="form.metaData" border max-height="400" stripe>
        <ElTableColumn fixed label="操作" width="70">
          <template #default="{ $index }">
            <ElButton
              link
              size="small"
              type="danger"
              @click="deleteMetaData($index)"
            >
              删除
            </ElButton>
          </template>
        </ElTableColumn>
        <ElTableColumn label="源字段" min-width="110">
          <template #default="{ row }">
            <ElSelect
              v-model="row.source"
              class="w-full"
              filterable
              placeholder="选择字段"
              size="small"
            >
              <ElOption
                v-for="field in sourceFieldsForMetadata"
                :key="field"
                :label="field"
                :value="field"
              />
            </ElSelect>
          </template>
        </ElTableColumn>
        <ElTableColumn label="重命名" min-width="100">
          <template #default="{ row }">
            <ElInput v-model="row.target" placeholder="新名称" size="small" />
          </template>
        </ElTableColumn>
        <ElTableColumn label="类型" min-width="110">
          <template #default="{ row }">
            <ElSelect v-model="row.category" class="w-full" size="small">
              <ElOption
                v-for="cat in categories"
                :key="cat"
                :label="cat"
                :value="cat"
              />
            </ElSelect>
          </template>
        </ElTableColumn>
        <ElTableColumn label="长度" width="90">
          <template #default="{ row }">
            <ElInputNumber
              v-model="row.lengthValue"
              controls-position="right"
              size="small"
            />
          </template>
        </ElTableColumn>
        <ElTableColumn label="精度" width="90">
          <template #default="{ row }">
            <ElInputNumber
              v-model="row.accuracy"
              controls-position="right"
              size="small"
            />
          </template>
        </ElTableColumn>
        <ElTableColumn label="Binary转换" min-width="110">
          <template #default="{ row }">
            <ElSelect
              v-model="row.binary"
              class="w-full"
              clearable
              size="small"
            >
              <ElOption v-for="b in binaries" :key="b" :label="b" :value="b" />
            </ElSelect>
          </template>
        </ElTableColumn>
        <ElTableColumn label="格式" min-width="160">
          <template #default="{ row }">
            <ElSelect
              v-model="row.formatValue"
              class="w-full"
              clearable
              filterable
              size="small"
            >
              <ElOption
                v-for="fmt in formats"
                :key="fmt"
                :label="fmt"
                :value="fmt"
              />
            </ElSelect>
          </template>
        </ElTableColumn>
        <ElTableColumn label="日期宽松" width="100">
          <template #default="{ row }">
            <ElSelect
              v-model="row.dateFormatLenient"
              class="w-full"
              clearable
              size="small"
            >
              <ElOption
                v-for="yn in yesOrNo"
                :key="yn"
                :label="yn"
                :value="yn"
              />
            </ElSelect>
          </template>
        </ElTableColumn>
        <ElTableColumn label="区域" min-width="120">
          <template #default="{ row }">
            <ElSelect
              v-model="row.locale"
              class="w-full"
              clearable
              filterable
              size="small"
            >
              <ElOption
                v-for="loc in filteredLocales"
                :key="loc"
                :label="loc"
                :value="loc"
              />
            </ElSelect>
          </template>
        </ElTableColumn>
        <ElTableColumn label="时区" min-width="140">
          <template #default="{ row }">
            <ElSelect
              v-model="row.timezone"
              class="w-full"
              clearable
              filterable
              size="small"
            >
              <ElOption
                v-for="tz in filteredTimezones"
                :key="tz"
                :label="tz"
                :value="tz"
              />
            </ElSelect>
          </template>
        </ElTableColumn>
        <ElTableColumn label="数字宽松转换" width="120">
          <template #default="{ row }">
            <ElSelect
              v-model="row.lenientNumberConversion"
              class="w-full"
              clearable
              size="small"
            >
              <ElOption
                v-for="yn in yesOrNo"
                :key="yn"
                :label="yn"
                :value="yn"
              />
            </ElSelect>
          </template>
        </ElTableColumn>
        <ElTableColumn label="编码" min-width="120">
          <template #default="{ row }">
            <ElSelect
              v-model="row.encoding"
              class="w-full"
              clearable
              filterable
              size="small"
            >
              <ElOption
                v-for="enc in filteredEncodings"
                :key="enc"
                :label="enc"
                :value="enc"
              />
            </ElSelect>
          </template>
        </ElTableColumn>
        <ElTableColumn label="小数位" min-width="80">
          <template #default="{ row }">
            <ElInput v-model="row.decimal" placeholder="小数位" size="small" />
          </template>
        </ElTableColumn>
        <ElTableColumn label="分组" min-width="80">
          <template #default="{ row }">
            <ElInput v-model="row.groupBy" placeholder="分组" size="small" />
          </template>
        </ElTableColumn>
        <ElTableColumn label="货币" min-width="80">
          <template #default="{ row }">
            <ElInput v-model="row.currency" placeholder="货币" size="small" />
          </template>
        </ElTableColumn>
      </ElTable>
    </ElTabPane>
    <ElTabPane label="运行参数" name="runningConfig">
      <ElFormItem label="并行数">
        <ElInputNumber
          v-model="form.parallel"
          :disabled="forbiddenParallel"
          :max="100"
          :min="1"
        />
      </ElFormItem>
    </ElTabPane>
  </ElTabs>
</template>
