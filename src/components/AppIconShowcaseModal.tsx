import React, { useState, useRef } from 'react';
import { X, Copy, Check, Download, Layers, Smartphone, Monitor, Palette, Sparkles } from 'lucide-react';

interface AppIconShowcaseModalProps {
  isOpen: boolean;
  onClose: () => void;
}

export type IconVariant = 'standard' | 'seal' | 'dark' | 'pure';

export const AppIconShowcaseModal: React.FC<AppIconShowcaseModalProps> = ({ isOpen, onClose }) => {
  const [activeVariant, setActiveVariant] = useState<IconVariant>('standard');
  const [copied, setCopied] = useState(false);
  const [activeTab, setActiveTab] = useState<'preview' | 'mockups' | 'specs' | 'code'>('preview');
  const canvasRef = useRef<HTMLCanvasElement | null>(null);

  if (!isOpen) return null;

  const variantInfo = {
    standard: {
      name: '标准宣纸温润版',
      nameEn: 'Standard Xuan Paper',
      file: '/app-icon.svg',
      desc: '现代标准 App 图标，具备微肌理宣纸质感、0.9px 顶部边缘光与 2.5px 墨韵微浮雕阴影，光学居中平衡。',
      bgType: 'light'
    },
    seal: {
      name: '传统朱砂印章版',
      nameEn: 'Cinnabar Seal Edition',
      file: '/app-icon-seal.svg',
      desc: '在右下角安全区钤印传统朱砂闲章，红润古朴，为应用赋予东方人文印记与醒目视觉锚点。',
      bgType: 'light'
    },
    dark: {
      name: '砚台黑曜暗黑版',
      nameEn: 'Ink Stone Dark Mode',
      file: '/app-icon-dark.svg',
      desc: '专为 OLED 及夜间模式重构，深黑砚台微光质感基底，配合温润象牙白金书法笔画。',
      bgType: 'dark'
    },
    pure: {
      name: '极简素面白描版',
      nameEn: 'Pure Minimalist Flat',
      file: '/app-icon-pure.svg',
      desc: '严格遵循用户原始 #F8F6F0 与 #2D1F1D 色值，纯平无阴影微边线设计，极致干净克制。',
      bgType: 'light'
    }
  };

  const handleCopySvg = async () => {
    try {
      const response = await fetch(variantInfo[activeVariant].file);
      const text = await response.text();
      await navigator.clipboard.writeText(text);
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    } catch {
      // fallback
    }
  };

  const handleDownloadSvg = async () => {
    try {
      const response = await fetch(variantInfo[activeVariant].file);
      const blob = await response.blob();
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `fragments-icon-${activeVariant}.svg`;
      document.body.appendChild(a);
      a.click();
      document.body.removeChild(a);
      URL.revokeObjectURL(url);
    } catch {
      // fallback
    }
  };

  const handleDownloadPng = async () => {
    try {
      const response = await fetch(variantInfo[activeVariant].file);
      const svgText = await response.text();
      const img = new Image();
      const svgBlob = new Blob([svgText], { type: 'image/svg+xml;charset=utf-8' });
      const url = URL.createObjectURL(svgBlob);

      img.onload = () => {
        const canvas = document.createElement('canvas');
        canvas.width = 512;
        canvas.height = 512;
        const ctx = canvas.getContext('2d');
        if (ctx) {
          ctx.drawImage(img, 0, 0, 512, 512);
          canvas.toBlob(blob => {
            if (blob) {
              const pngUrl = URL.createObjectURL(blob);
              const a = document.createElement('a');
              a.href = pngUrl;
              a.download = `fragments-icon-${activeVariant}-512x512.png`;
              document.body.appendChild(a);
              a.click();
              document.body.removeChild(a);
              URL.revokeObjectURL(pngUrl);
            }
          });
        }
        URL.revokeObjectURL(url);
      };
      img.src = url;
    } catch {
      // fallback
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-5 bg-black/60 backdrop-blur-sm animate-in fade-in duration-200">
      <canvas ref={canvasRef} className="hidden" />

      <div
        className="bg-[#FCFAF7] border border-[#EBE6DC] w-full max-w-xl max-h-[92vh] rounded-3xl shadow-2xl flex flex-col overflow-hidden text-[#1E1D1B] animate-in zoom-in-95 duration-200"
        onClick={e => e.stopPropagation()}
      >
        {/* Modal Header */}
        <div className="px-5 py-4 border-b border-[#ECE7DC] flex items-center justify-between bg-white/70 backdrop-blur-md">
          <div className="flex items-center gap-2.5">
            <div className="w-8 h-8 rounded-xl overflow-hidden shadow-xs border border-[#E5DFD4]">
              <img src="/app-icon.svg" alt="App Icon" className="w-full h-full object-cover" />
            </div>
            <div>
              <h2 className="text-base font-bold text-[#1E1D1B] leading-snug">App 图标重构规范与导出</h2>
              <p className="text-xs text-[#75716B]">基于书法矢量路径与现代系统图标工业级重构</p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="p-1.5 rounded-full hover:bg-black/5 text-[#75716B] hover:text-[#1E1D1B] transition-colors"
            aria-label="关闭"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Tab Switcher */}
        <div className="flex items-center gap-1 px-5 pt-3 border-b border-[#ECE7DC] bg-[#FAF8F3] text-xs">
          <button
            type="button"
            onClick={() => setActiveTab('preview')}
            className={`px-3 py-2 font-medium border-b-2 transition-all flex items-center gap-1.5 ${
              activeTab === 'preview'
                ? 'border-[#F09F33] text-[#1E1D1B] font-semibold'
                : 'border-transparent text-[#75716B] hover:text-[#1E1D1B]'
            }`}
          >
            <Sparkles className="w-3.5 h-3.5" />
            <span>图标预览</span>
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('mockups')}
            className={`px-3 py-2 font-medium border-b-2 transition-all flex items-center gap-1.5 ${
              activeTab === 'mockups'
                ? 'border-[#F09F33] text-[#1E1D1B] font-semibold'
                : 'border-transparent text-[#75716B] hover:text-[#1E1D1B]'
            }`}
          >
            <Smartphone className="w-3.5 h-3.5" />
            <span>真机效果</span>
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('specs')}
            className={`px-3 py-2 font-medium border-b-2 transition-all flex items-center gap-1.5 ${
              activeTab === 'specs'
                ? 'border-[#F09F33] text-[#1E1D1B] font-semibold'
                : 'border-transparent text-[#75716B] hover:text-[#1E1D1B]'
            }`}
          >
            <Layers className="w-3.5 h-3.5" />
            <span>设计解构与参数</span>
          </button>
        </div>

        {/* Modal Scrollable Body */}
        <div className="flex-1 overflow-y-auto p-5 space-y-5">
          {/* Variant Selector Cards */}
          <div>
            <div className="flex items-center justify-between mb-2">
              <span className="text-xs font-semibold text-[#75716B] uppercase tracking-wider">选择图标版本</span>
              <span className="text-xs text-[#A8A29A]">512 × 512 Vector SVG</span>
            </div>
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-2.5">
              {(Object.keys(variantInfo) as IconVariant[]).map(key => {
                const isSelected = activeVariant === key;
                return (
                  <button
                    key={key}
                    type="button"
                    onClick={() => setActiveVariant(key)}
                    className={`p-2.5 rounded-2xl border text-left transition-all flex flex-col items-center gap-2 ${
                      isSelected
                        ? 'border-[#F09F33] bg-[#FDF7EE] shadow-xs ring-1 ring-[#F09F33]'
                        : 'border-[#EAE5DC] bg-white hover:border-[#D5CFCE] hover:bg-[#FBF9F6]'
                    }`}
                  >
                    <div className="w-14 h-14 rounded-2xl overflow-hidden shadow-sm border border-black/5 shrink-0">
                      <img src={variantInfo[key].file} alt={variantInfo[key].name} className="w-full h-full object-cover" />
                    </div>
                    <div className="text-center w-full">
                      <p className={`text-xs font-semibold truncate ${isSelected ? 'text-[#1E1D1B]' : 'text-[#4A4543]'}`}>
                        {variantInfo[key].name.split('（')[0]}
                      </p>
                      <p className="text-[10px] text-[#8C867E] truncate">{variantInfo[key].nameEn}</p>
                    </div>
                  </button>
                );
              })}
            </div>
          </div>

          {/* TAB 1: Preview & Hero */}
          {activeTab === 'preview' && (
            <div className="space-y-4">
              {/* Hero Canvas with Wallpaper Background */}
              <div className="relative rounded-2xl p-8 flex flex-col items-center justify-center bg-gradient-to-b from-[#EFECE6] to-[#E3DFD5] border border-[#DDD8CD] overflow-hidden min-h-[260px]">
                {/* Background ambient lighting */}
                <div className="absolute inset-0 bg-[radial-gradient(circle_at_center,_rgba(255,255,255,0.7)_0%,_rgba(255,255,255,0)_70%)] pointer-events-none" />

                {/* The Main 512 SVG Icon Display */}
                <div className="relative group">
                  <div className="w-36 h-36 sm:w-44 sm:h-44 rounded-[32px] sm:rounded-[38px] shadow-2xl transition-transform duration-300 group-hover:scale-105 overflow-hidden">
                    <img
                      src={variantInfo[activeVariant].file}
                      alt="Reconstructed App Icon"
                      className="w-full h-full object-contain"
                    />
                  </div>
                </div>

                <div className="mt-4 text-center">
                  <p className="text-sm font-bold text-[#1E1D1B]">{variantInfo[activeVariant].name}</p>
                  <p className="text-xs text-[#75716B] max-w-sm mt-1">{variantInfo[activeVariant].desc}</p>
                </div>
              </div>

              {/* Multi-Size Scaling Check (Favicon / 64px / 32px / 16px) */}
              <div className="p-4 rounded-2xl bg-white border border-[#EAE5DC] space-y-3">
                <div className="flex items-center justify-between">
                  <span className="text-xs font-semibold text-[#1E1D1B] flex items-center gap-1.5">
                    <Monitor className="w-3.5 h-3.5 text-[#F09F33]" />
                    <span>多尺寸锐利度测试 (Retina & Micro-scale)</span>
                  </span>
                  <span className="text-[11px] text-[#8C867E]">矢量无损保真</span>
                </div>
                <div className="flex items-end justify-around py-2">
                  <div className="flex flex-col items-center gap-1.5">
                    <div className="w-16 h-16 rounded-[14px] shadow-sm overflow-hidden border border-black/5">
                      <img src={variantInfo[activeVariant].file} alt="64px" className="w-full h-full object-cover" />
                    </div>
                    <span className="text-[10px] text-[#8C867E]">64 × 64</span>
                  </div>
                  <div className="flex flex-col items-center gap-1.5">
                    <div className="w-12 h-12 rounded-[11px] shadow-sm overflow-hidden border border-black/5">
                      <img src={variantInfo[activeVariant].file} alt="48px" className="w-full h-full object-cover" />
                    </div>
                    <span className="text-[10px] text-[#8C867E]">48 × 48</span>
                  </div>
                  <div className="flex flex-col items-center gap-1.5">
                    <div className="w-8 h-8 rounded-[7px] shadow-xs overflow-hidden border border-black/5">
                      <img src={variantInfo[activeVariant].file} alt="32px" className="w-full h-full object-cover" />
                    </div>
                    <span className="text-[10px] text-[#8C867E]">32 × 32</span>
                  </div>
                  <div className="flex flex-col items-center gap-1.5">
                    <div className="w-5 h-5 rounded-[4px] shadow-2xs overflow-hidden border border-black/5">
                      <img src={variantInfo[activeVariant].file} alt="16px" className="w-full h-full object-cover" />
                    </div>
                    <span className="text-[10px] text-[#8C867E]">16 × 16</span>
                  </div>
                </div>
              </div>
            </div>
          )}

          {/* TAB 2: Device Mockups */}
          {activeTab === 'mockups' && (
            <div className="space-y-4">
              {/* iOS Home Screen Mockup */}
              <div className="p-5 rounded-2xl bg-gradient-to-br from-[#2C3440] via-[#1E232A] to-[#12151A] text-white border border-white/10 space-y-4">
                <div className="flex items-center justify-between text-xs text-white/70">
                  <span>iOS / iPadOS 桌面效果模拟</span>
                  <span className="text-[10px] bg-white/10 px-2 py-0.5 rounded-full">Retina Squircle</span>
                </div>
                <div className="flex items-center justify-center gap-6 py-3">
                  <div className="flex flex-col items-center gap-1.5">
                    <div className="w-16 h-16 rounded-[14.5px] shadow-lg overflow-hidden border border-white/10">
                      <img src={variantInfo[activeVariant].file} alt="App on iOS" className="w-full h-full object-cover" />
                    </div>
                    <span className="text-[11px] font-medium text-white/90">Fragments</span>
                  </div>

                  <div className="flex flex-col items-center gap-1.5 opacity-60">
                    <div className="w-16 h-16 rounded-[14.5px] bg-[#E5E2DC] flex items-center justify-center shadow-lg border border-white/10">
                      <span className="text-xs font-serif text-[#1E1D1B]">Notes</span>
                    </div>
                    <span className="text-[11px] text-white/70">备忘录</span>
                  </div>

                  <div className="flex flex-col items-center gap-1.5 opacity-60">
                    <div className="w-16 h-16 rounded-[14.5px] bg-[#34A853]/20 border border-[#34A853]/40 flex items-center justify-center shadow-lg">
                      <span className="text-xs font-sans text-emerald-300">Tasks</span>
                    </div>
                    <span className="text-[11px] text-white/70">提醒</span>
                  </div>
                </div>
              </div>

              {/* Android Adaptive Icon Shapes */}
              <div className="p-4 rounded-2xl bg-white border border-[#EAE5DC] space-y-3">
                <div className="flex items-center justify-between text-xs font-semibold text-[#1E1D1B]">
                  <span>Android 14/15 自适应图标掩膜 (Adaptive Icon Masks)</span>
                  <span className="text-[11px] text-[#8C867E]">100% 处于安全中心区</span>
                </div>
                <div className="grid grid-cols-3 gap-3 text-center py-2">
                  <div className="flex flex-col items-center gap-1.5">
                    <div className="w-14 h-14 rounded-full overflow-hidden shadow-sm border border-black/10">
                      <img src={variantInfo[activeVariant].file} alt="Circle" className="w-full h-full object-cover scale-110" />
                    </div>
                    <span className="text-[10px] text-[#8C867E]">圆形掩膜 (Circle)</span>
                  </div>
                  <div className="flex flex-col items-center gap-1.5">
                    <div className="w-14 h-14 rounded-2xl overflow-hidden shadow-sm border border-black/10">
                      <img src={variantInfo[activeVariant].file} alt="Squircle" className="w-full h-full object-cover" />
                    </div>
                    <span className="text-[10px] text-[#8C867E]">超椭圆 (Squircle)</span>
                  </div>
                  <div className="flex flex-col items-center gap-1.5">
                    <div className="w-14 h-14 rounded-xl overflow-hidden shadow-sm border border-black/10">
                      <img src={variantInfo[activeVariant].file} alt="Teardrop" className="w-full h-full object-cover" />
                    </div>
                    <span className="text-[10px] text-[#8C867E]">圆角矩形 (Rounded)</span>
                  </div>
                </div>
              </div>
            </div>
          )}

          {/* TAB 3: Design Specs & Math */}
          {activeTab === 'specs' && (
            <div className="space-y-3 text-xs">
              <div className="p-4 rounded-2xl bg-white border border-[#EAE5DC] space-y-2.5">
                <h3 className="font-bold text-[#1E1D1B] flex items-center gap-1.5">
                  <Palette className="w-3.5 h-3.5 text-[#F09F33]" />
                  <span>重构核心几何与参数规范</span>
                </h3>
                <div className="grid grid-cols-2 gap-2 pt-1 text-[11px]">
                  <div className="p-2.5 rounded-xl bg-[#FAF8F3] border border-[#ECE7DC]">
                    <span className="text-[#8C867E] block">标准画布尺寸</span>
                    <strong className="text-[#1E1D1B] text-xs font-mono">512 × 512 px</strong>
                  </div>
                  <div className="p-2.5 rounded-xl bg-[#FAF8F3] border border-[#ECE7DC]">
                    <span className="text-[#8C867E] block">外轮廓曲率 (Corner)</span>
                    <strong className="text-[#1E1D1B] text-xs font-mono">rx=115 ry=115 (22.46%)</strong>
                  </div>
                  <div className="p-2.5 rounded-xl bg-[#FAF8F3] border border-[#ECE7DC]">
                    <span className="text-[#8C867E] block">书法矩阵变换</span>
                    <strong className="text-[#1E1D1B] text-xs font-mono">translate(57.1, 433.1)</strong>
                  </div>
                  <div className="p-2.5 rounded-xl bg-[#FAF8F3] border border-[#ECE7DC]">
                    <span className="text-[#8C867E] block">缩放比例 (Scale)</span>
                    <strong className="text-[#1E1D1B] text-xs font-mono">0.029, -0.029 (Y 翻转)</strong>
                  </div>
                </div>
              </div>

              <div className="p-4 rounded-2xl bg-white border border-[#EAE5DC] space-y-2 text-[11px] text-[#4A4543]">
                <h4 className="font-bold text-[#1E1D1B]">重构工艺说明：</h4>
                <ul className="list-disc pl-4 space-y-1">
                  <li><strong>严格保留矢量原貌</strong>：原样采用用户输入的两段完整书法贝塞尔曲线路径（M6374 与 M8295 锚点无损保真）。</li>
                  <li><strong>光学重心几何修正</strong>：原始路径在 (266.9, 266.9) 偏向右下。重构后精准修正至 (256, 254)，垂直微提 2px 抵消书法底部重笔视觉沉降。</li>
                  <li><strong>双重微浮雕墨韵</strong>：采用 SVG <code className="text-[#C77A1A]">feDropShadow</code> 双阶滤波，模拟松烟徽墨渗透并浮凸于手工宣纸的质感。</li>
                  <li><strong>顶部环境微倒角</strong>：顶部引入 <code className="text-[#C77A1A]">#bevelLight</code> 0.9px 高光倒角，确保在任何纯白或纯黑背景壁纸中轮廓利落立体。</li>
                </ul>
              </div>
            </div>
          )}
        </div>

        {/* Modal Footer Actions */}
        <div className="px-5 py-4 border-t border-[#ECE7DC] bg-white flex flex-wrap items-center justify-between gap-2.5">
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={handleCopySvg}
              className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold bg-[#F7F4ED] hover:bg-[#EFEAE0] text-[#1E1D1B] border border-[#DDD7CB] active:scale-95 transition-all cursor-pointer"
            >
              {copied ? <Check className="w-3.5 h-3.5 text-emerald-600" /> : <Copy className="w-3.5 h-3.5" />}
              <span>{copied ? '已复制 SVG 源码' : '复制 SVG 代码'}</span>
            </button>
          </div>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={handleDownloadPng}
              className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold bg-white hover:bg-[#FAF8F4] text-[#1E1D1B] border border-[#DDD7CB] active:scale-95 transition-all cursor-pointer shadow-2xs"
            >
              <Download className="w-3.5 h-3.5 text-[#75716B]" />
              <span>下载 512px PNG</span>
            </button>

            <button
              type="button"
              onClick={handleDownloadSvg}
              className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl text-xs font-semibold bg-[#1E1D1B] hover:bg-[#353330] text-white active:scale-95 transition-all cursor-pointer shadow-xs"
            >
              <Download className="w-3.5 h-3.5" />
              <span>下载标准 SVG 图标</span>
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};
