<template>
  <svg viewBox="0 0 620 320" fill="none" aria-hidden="true">
    <defs>
      <linearGradient id="rack" x2=".9" y2=".8">
        <stop stop-color="#fff" /><stop offset="1" stop-color="#93c5fd" />
      </linearGradient>
      <linearGradient id="facet" x2=".2" y2="1">
        <stop stop-color="#a5e0ff" /><stop offset="1" stop-color="#3b82f6" />
      </linearGradient>
      <linearGradient id="beam" x2="0" y2="1">
        <stop stop-color="#a5f3fc" stop-opacity="0" /><stop offset="1" stop-color="#a5f3fc" stop-opacity=".56" />
      </linearGradient>
      <g id="node" stroke="#c6e8ff" stroke-linejoin="round">
        <path d="M-50 0v16L0 41l50-25V0" fill="#316ad7" />
        <path d="M-50 0v16L0 41V25Z" fill="url(#facet)" />
        <path d="M-50 0 0-25 50 0 0 25Z" fill="url(#rack)" />
        <path d="m-40 12 19 9.5" stroke="#fff" stroke-width="3" stroke-linecap="round" />
        <path d="m31 18 10-5" stroke="#67e8f9" stroke-width="3" stroke-dasharray="3 3" />
      </g>
    </defs>
    <g stroke="#dbeafe" stroke-opacity=".12">
      <path v-for="i in 13" :key="i" :d="`M${i*54-440} 0l640 320M${i*54+320} 0l-640 320`" />
    </g>
    <g stroke="#93c5fd" stroke-width="1.6" stroke-linejoin="round">
      <path d="m0 180 90-45 220 110 220-110 90 45M26 258l284-142 284 142M124 320l186-93 186 93" />
      <path d="M48 94l262 131L572 94M70 298l240-120 240 120" stroke-dasharray="5 6" />
    </g>
    <g fill="#a5f3fc" stroke="#fff">
      <circle cx="175" cy="177.5" r="4" /><circle cx="450" cy="175" r="4" />
      <circle cx="152" cy="195" r="3" /><circle cx="405" cy="274.5" r="3" />
      <circle cx="51" cy="245.5" r="3" /><circle cx="577" cy="249.5" r="3" />
    </g>
    <use href="#node" x="90" y="110" /><use href="#node" x="90" y="86" /><use href="#node" x="90" y="62" />
    <use href="#node" x="530" y="110" />
    <path d="M510 97a16 16 0 0 1-1-32 23 23 0 0 1 45 2 15 15 0 0 1-2 30Z" fill="url(#rack)" stroke="#fff" />
    <path d="M531 86V63m-9 9 9-9 9 9" stroke="#2563eb" stroke-width="4" stroke-linecap="round" stroke-linejoin="round" />
    <g transform="translate(310 213)">
      <path d="M-138 4 0-65 138 4 0 73Z" fill="#172d82" opacity=".4" />
      <use href="#node" transform="translate(0 -20) scale(2.5 2.1)" />
      <path d="M-94-20 0-67 94-20 0 27Z" fill="#2563eb" stroke="#fff" stroke-width="2" />
      <path d="M-68-20V-151H68V-20L0 14Z" fill="url(#beam)" />
      <path d="M-68-20 0-54 68-20 0 14Z" stroke="#a5f3fc" />
      <path d="M0-187 68-153 0-119-68-153Z" fill="url(#rack)" stroke="white" />
      <path d="M-68-153 0-119V-43l-68-34Z" fill="url(#facet)" stroke="white" />
      <path d="M68-153 0-119V-43l68-34Z" fill="#2356d8" stroke="#dbeafe" />
      <path d="M0-175q5 17 44 22-39 5-44 22-5-17-44-22 39-5 44-22Z" fill="#2563eb" />
      <text transform="matrix(1 .5 0 1 -55 -95)" font-size="36" font-weight="700" fill="#fff">AI</text>
      <path d="m13-77 10-5 6-21 7 27 7-22 13-6" stroke="#bafaff" stroke-width="3" stroke-linecap="round" stroke-linejoin="round" />
    </g>
    <g stroke="#d8f6ff" stroke-dasharray="2 5">
      <path d="M183 125V46m253 76V27M90 198v42m450-43v40" />
    </g>
    <g fill="#fff"><circle cx="183" cy="46" r="3" /><circle cx="436" cy="27" r="3" /></g>
  </svg>
</template>
