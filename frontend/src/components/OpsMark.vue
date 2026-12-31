<template>
  <svg viewBox="0 0 48 48" :width="size" :height="size" fill="none" aria-hidden="true">
    <path d="M24 2 44 13.5v21L24 46 4 34.5v-21z" :fill="inverse ? '#fff' : '#2563eb'" />
    <path d="m4 13.5 20 11V46L4 34.5z" :fill="inverse ? '#b4d6ff' : '#1d4ed8'" />
    <path d="m44 13.5-20 11V46l20-11.5z" :fill="inverse ? '#e1efff' : '#3b82f6'" />
    <path d="M24 9c2.2 10.6 4.4 12.8 15 15-10.6 2.2-12.8 4.4-15 15-2.2-10.6-4.4-12.8-15-15 10.6-2.2 12.8-4.4 15-15Z"
          :fill="inverse ? '#2563eb' : 'white'" />
  </svg>
</template>

<script setup>
defineProps({ size: { type: Number, default: 38 }, inverse: Boolean })
</script>
