<script setup lang="ts">
import { ref } from 'vue'
import type { UploadFileInfo } from 'naive-ui'
import {
  NButton,
  NCard,
  NFormItem,
  NIcon,
  NImage,
  NInput,
  NP,
  NSpace,
  NSpin,
  NText,
  NUpload,
  NUploadDragger,
  useMessage,
} from 'naive-ui'
import { CloudUploadOutline } from '@vicons/ionicons5'
import { uploadFile } from '@/api/file'
import type { FileVO } from '@/api/types'

const message = useMessage()

const uploading = ref(false)
const result = ref<FileVO | null>(null)

async function handleUpload({ file }: { file: UploadFileInfo }) {
  if (!file.file || uploading.value) return
  uploading.value = true
  try {
    result.value = await uploadFile(file.file)
    message.success('上传成功')
  } catch {
    // 拦截器已提示
  } finally {
    uploading.value = false
  }
}

function copy(text: string) {
  navigator.clipboard.writeText(text).then(() => message.success('已复制'))
}
</script>

<template>
  <div class="file-page">
    <n-card :bordered="false" title="文件上传" class="file-card">
      <n-spin :show="uploading">
        <n-upload
          :default-upload="false"
          :show-file-list="false"
          :disabled="uploading"
          accept="image/jpeg,image/png,image/gif,image/webp"
          @before-upload="handleUpload"
        >
          <n-upload-dragger class="upload-dragger">
            <div class="upload-icon">
              <n-icon size="36" :depth="3"><CloudUploadOutline /></n-icon>
            </div>
            <n-text class="upload-title">点击或拖拽图片到此处上传</n-text>
            <n-p depth="3" class="upload-hint">支持 jpg / png / gif / webp，单张不超过 5MB</n-p>
          </n-upload-dragger>
        </n-upload>
      </n-spin>

      <n-card v-if="result" title="上传结果" style="margin-top: 16px" size="small">
        <n-space vertical :size="12">
          <n-form-item label="fileCode" label-placement="left" label-width="80">
            <n-input :value="result.fileCode" readonly>
              <template #suffix>
                <n-button text type="primary" @click="copy(result.fileCode)">复制</n-button>
              </template>
            </n-input>
          </n-form-item>
          <n-form-item label="URL" label-placement="left" label-width="80">
            <n-input :value="result.url" readonly>
              <template #suffix>
                <n-button text type="primary" @click="copy(result.url)">复制</n-button>
              </template>
            </n-input>
          </n-form-item>
          <n-text depth="3" style="font-size: 12px">
            <span v-if="result.width && result.height"
              >尺寸 {{ result.width }} × {{ result.height }}</span
            >
            <span v-if="result.size"> · 大小 {{ (result.size / 1024).toFixed(2) }} KB</span>
          </n-text>
          <div v-if="result.url.match(/\.(png|jpe?g|gif|webp)$/i)" class="preview">
            <n-image :src="result.url" width="200" />
          </div>
        </n-space>
      </n-card>
    </n-card>
  </div>
</template>

<style scoped>
.file-page {
  max-width: 720px;
  margin: 0 auto;
}

.file-card {
  border-radius: 8px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);
}

.upload-dragger {
  padding: 32px 16px;
}

.upload-icon {
  display: flex;
  justify-content: center;
  margin-bottom: 8px;
  color: var(--n-text-color-3);
}

.upload-title {
  font-size: 15px;
}

.upload-hint {
  margin: 8px 0 0;
  font-size: 12px;
}

.preview {
  line-height: 0;
}
</style>
