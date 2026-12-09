<script setup lang="ts">
import { ref } from 'vue'
import {
  NButton,
  NCard,
  NFormItem,
  NImage,
  NInput,
  NP,
  NSpace,
  NText,
  NUpload,
  NUploadDragger,
  useMessage,
} from 'naive-ui'
import type { UploadFileInfo } from 'naive-ui'
import { CloudUploadOutline } from '@vicons/ionicons5'
import { uploadFile } from '@/api/file'
import type { FileVO } from '@/api/types'

const message = useMessage()

const uploading = ref(false)
const result = ref<FileVO | null>(null)

async function handleUpload({ file }: { file: UploadFileInfo }) {
  if (!file.file) return
  uploading.value = true
  try {
    const vo = await uploadFile(file.file)
    result.value = vo
    message.success('上传成功')
  } catch {
    message.error('上传失败')
  } finally {
    uploading.value = false
  }
}

function copy(text: string) {
  navigator.clipboard.writeText(text).then(() => message.success('已复制'))
}
</script>

<template>
  <n-card :bordered="false" title="文件上传">
    <n-upload
      :default-upload="false"
      :show-file-list="false"
      accept="image/*,.pdf,.doc,.docx,.xls,.xlsx,.txt,.zip"
      @before-upload="handleUpload"
    >
      <n-upload-dragger>
        <div style="margin-bottom: 12px">
          <n-icon size="48" :depth="3"><CloudUploadOutline /></n-icon>
        </div>
        <n-text style="font-size: 16px">点击或拖拽文件到此处上传</n-text>
        <n-p depth="3" style="margin-top: 8px">
          支持图片、文档、压缩包等常见格式
        </n-p>
      </n-upload-dragger>
    </n-upload>

    <n-card v-if="result" title="上传结果" style="margin-top: 16px" size="small">
      <n-space vertical>
        <n-form-item label="fileCode" label-placement="left">
          <n-input :value="result.fileCode" readonly>
            <template #suffix>
              <n-button text type="primary" @click="copy(result.fileCode)">复制</n-button>
            </template>
          </n-input>
        </n-form-item>
        <n-form-item label="URL" label-placement="left">
          <n-input :value="result.url" readonly>
            <template #suffix>
              <n-button text type="primary" @click="copy(result.url)">复制</n-button>
            </template>
          </n-input>
        </n-form-item>
        <div v-if="result.width && result.height">
          尺寸：{{ result.width }} × {{ result.height }}
        </div>
        <div v-if="result.size">大小：{{ (result.size / 1024).toFixed(2) }} KB</div>
        <n-image v-if="result.url.match(/\.(png|jpe?g|gif|webp)$/i)" :src="result.url" width="200" />
      </n-space>
    </n-card>
  </n-card>
</template>
