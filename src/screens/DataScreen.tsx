import React, { useState, useMemo } from 'react';
import {
  Download,
  FolderTree,
  FileText,
  Folder,
  Check,
  Copy,
  Layers,
  Sparkles,
  Info,
  Archive,
  ChevronRight,
  ChevronDown,
  Tag as TagIcon
} from 'lucide-react';
import { useFragments } from '../context/FragmentsContext';
import {
  ExportOptions,
  buildExportZip,
  downloadBlob,
  prepareExportStructure,
  buildNoteFileContent,
  sanitizeFileName,
  formatExportDate
} from '../utils/exportUtils';
import { Note } from '../types';

export const DataScreen: React.FC = () => {
  const { notes, tags } = useFragments();

  // Export settings state
  const [format, setFormat] = useState<'txt' | 'md'>('md');
  const [headerLanguage, setHeaderLanguage] = useState<'zh' | 'en'>('zh');
  const [isExporting, setIsExporting] = useState(false);
  const [exportSuccess, setExportSuccess] = useState<string | null>(null);
  const [copySuccess, setCopySuccess] = useState(false);
  const [singleDownloadSuccess, setSingleDownloadSuccess] = useState(false);

  // Selected note for preview
  const [previewNoteId, setPreviewNoteId] = useState<number | null>(() => {
    return notes.length > 0 ? notes[0].id : null;
  });

  // Folder tree expanded state
  const [expandedFolders, setExpandedFolders] = useState<Record<string, boolean>>({});

  const options: ExportOptions = useMemo(
    () => ({
      format,
      headerLanguage
    }),
    [format, headerLanguage]
  );

  // Computed structure preview
  const exportStructure = useMemo(() => {
    return prepareExportStructure(notes, tags, options);
  }, [notes, tags, options]);

  // Selected note for live file preview
  const selectedPreviewNote = useMemo(() => {
    if (previewNoteId === null) return notes[0] || null;
    return notes.find(n => n.id === previewNoteId) || notes[0] || null;
  }, [notes, previewNoteId]);

  const previewNoteContent = useMemo(() => {
    if (!selectedPreviewNote) return '';
    return buildNoteFileContent(selectedPreviewNote, tags, options);
  }, [selectedPreviewNote, tags, options]);

  const previewFileName = useMemo(() => {
    if (!selectedPreviewNote) return '';
    const base = sanitizeFileName(
      selectedPreviewNote.title,
      selectedPreviewNote.content,
      selectedPreviewNote.id
    );
    return `${base}.${format}`;
  }, [selectedPreviewNote, format]);

  // Toggle folder expansion in directory tree
  const toggleFolder = (folderName: string) => {
    setExpandedFolders(prev => ({
      ...prev,
      [folderName]: !prev[folderName]
    }));
  };

  // Main Export Handler
  const handleExportZip = async () => {
    if (notes.length === 0) {
      alert('There are no notes to export. Create some fragments first.');
      return;
    }

    try {
      setIsExporting(true);
      setExportSuccess(null);

      const { blob, rootFolderName, totalFiles } = await buildExportZip(notes, tags, options);
      const zipFileName = `${rootFolderName}.zip`;

      downloadBlob(blob, zipFileName);

      setExportSuccess(
        `Successfully exported ${totalFiles} note files across ${exportStructure.folders.length} folder${
          exportStructure.folders.length > 1 ? 's' : ''
        } as "${zipFileName}".`
      );

      setTimeout(() => {
        setExportSuccess(null);
      }, 7000);
    } catch (err) {
      console.error('Export failed:', err);
      alert('Failed to generate export archive. Please try again.');
    } finally {
      setIsExporting(false);
    }
  };

  // Quick single note copy
  const handleCopyPreview = async () => {
    if (!previewNoteContent) return;
    try {
      await navigator.clipboard.writeText(previewNoteContent);
      setCopySuccess(true);
      setTimeout(() => setCopySuccess(false), 2000);
    } catch {
      // fallback
    }
  };

  // Quick single note download
  const handleDownloadSingleNote = () => {
    if (!selectedPreviewNote) return;
    const blob = new Blob([previewNoteContent], { type: 'text/plain;charset=utf-8' });
    downloadBlob(blob, previewFileName);
    setSingleDownloadSuccess(true);
    setTimeout(() => setSingleDownloadSuccess(false), 2000);
  };

  // Untagged count
  const untaggedCount = useMemo(() => {
    return notes.filter(n => !n.tagIds || n.tagIds.length === 0).length;
  }, [notes]);

  const dateFolderStr = `Fragments_Export_${formatExportDate()}`;

  return (
    <div className="pb-28 pt-6 px-4 max-w-2xl mx-auto space-y-6">
      {/* Top Header */}
      <header className="flex flex-col gap-1">
        <div className="flex items-center gap-2">
          <div className="w-8 h-8 rounded-lg bg-[#EAE6DF] flex items-center justify-center text-[#1E1D1B]">
            <Archive className="w-4 h-4" />
          </div>
          <h1 className="text-xl font-bold tracking-tight text-[#1E1D1B]">Data & Export</h1>
        </div>
        <p className="text-xs text-[#75716B]">
          Export your notes into structured folders with clean plain text formatting.
        </p>
      </header>

      {/* Overview Stats */}
      <div className="grid grid-cols-3 gap-2.5">
        <div className="bg-white p-3 rounded-2xl border border-[#EFECE6] shadow-xs">
          <p className="text-[11px] font-medium text-[#A39F98] uppercase tracking-wider">Notes</p>
          <p className="text-xl font-bold text-[#1E1D1B] mt-0.5">{notes.length}</p>
        </div>
        <div className="bg-white p-3 rounded-2xl border border-[#EFECE6] shadow-xs">
          <p className="text-[11px] font-medium text-[#A39F98] uppercase tracking-wider">Tags</p>
          <p className="text-xl font-bold text-[#1E1D1B] mt-0.5">{tags.length}</p>
        </div>
        <div className="bg-white p-3 rounded-2xl border border-[#EFECE6] shadow-xs">
          <p className="text-[11px] font-medium text-[#A39F98] uppercase tracking-wider">Untagged</p>
          <p className="text-xl font-bold text-[#75716B] mt-0.5">{untaggedCount}</p>
        </div>
      </div>

      {/* Primary Export Action Card */}
      <section className="bg-white rounded-2xl border border-[#EFECE6] p-5 shadow-xs space-y-5">
        <div className="flex items-start justify-between gap-3">
          <div className="space-y-1">
            <h2 className="text-base font-semibold text-[#1E1D1B] flex items-center gap-2">
              <Download className="w-4 h-4 text-[#F09F33]" />
              Export Notes Archive
            </h2>
            <p className="text-xs text-[#75716B]">
              Packages all notes into a ZIP file sorted by tag directories.
            </p>
          </div>
          <span className="text-[11px] px-2 py-0.5 rounded-full bg-[#F4F1EA] text-[#75716B] font-mono shrink-0">
            .ZIP
          </span>
        </div>

        {/* Options Row */}
        <div className="space-y-4 pt-1">
          {/* Format Selection */}
          <div className="space-y-1.5">
            <label className="text-xs font-semibold text-[#4A4742] flex items-center justify-between">
              <span>File Format</span>
              <span className="text-[11px] font-normal text-[#A39F98]">
                {format === 'md' ? 'Markdown friendly' : 'Pure plain text'}
              </span>
            </label>
            <div className="grid grid-cols-2 gap-2">
              <button
                type="button"
                onClick={() => setFormat('md')}
                className={`py-2 px-3 rounded-xl border text-xs font-medium flex items-center justify-center gap-1.5 transition-all ${
                  format === 'md'
                    ? 'border-[#1E1D1B] bg-[#1E1D1B] text-white shadow-xs'
                    : 'border-[#EFECE6] bg-[#FAF8F5] text-[#75716B] hover:bg-[#F2EFE9]'
                }`}
              >
                <FileText className="w-3.5 h-3.5" />
                <span>Markdown (.md)</span>
                <span className={`text-[10px] ml-0.5 px-1 rounded ${format === 'md' ? 'bg-white/20 text-white' : 'bg-[#EAE6DF] text-[#75716B]'}`}>
                  Recommended
                </span>
              </button>

              <button
                type="button"
                onClick={() => setFormat('txt')}
                className={`py-2 px-3 rounded-xl border text-xs font-medium flex items-center justify-center gap-1.5 transition-all ${
                  format === 'txt'
                    ? 'border-[#1E1D1B] bg-[#1E1D1B] text-white shadow-xs'
                    : 'border-[#EFECE6] bg-[#FAF8F5] text-[#75716B] hover:bg-[#F2EFE9]'
                }`}
              >
                <FileText className="w-3.5 h-3.5" />
                <span>Plain Text (.txt)</span>
              </button>
            </div>
          </div>

          {/* Header Tag Style Selection */}
          <div className="space-y-1.5">
            <label className="text-xs font-semibold text-[#4A4742] flex items-center justify-between">
              <span>Header Label Language</span>
              <span className="text-[11px] font-normal text-[#A39F98]">
                {headerLanguage === 'zh' ? '[标题] / [时间] / [标签]' : '[Title] / [Date] / [Tags]'}
              </span>
            </label>
            <div className="grid grid-cols-2 gap-2">
              <button
                type="button"
                onClick={() => setHeaderLanguage('zh')}
                className={`py-2 px-3 rounded-xl border text-xs font-medium flex items-center justify-center gap-1.5 transition-all ${
                  headerLanguage === 'zh'
                    ? 'border-[#1E1D1B] bg-[#1E1D1B] text-white shadow-xs'
                    : 'border-[#EFECE6] bg-[#FAF8F5] text-[#75716B] hover:bg-[#F2EFE9]'
                }`}
              >
                <span>[标题] [时间] [标签]</span>
              </button>

              <button
                type="button"
                onClick={() => setHeaderLanguage('en')}
                className={`py-2 px-3 rounded-xl border text-xs font-medium flex items-center justify-center gap-1.5 transition-all ${
                  headerLanguage === 'en'
                    ? 'border-[#1E1D1B] bg-[#1E1D1B] text-white shadow-xs'
                    : 'border-[#EFECE6] bg-[#FAF8F5] text-[#75716B] hover:bg-[#F2EFE9]'
                }`}
              >
                <span>[Title] [Date] [Tags]</span>
              </button>
            </div>
          </div>
        </div>

        {/* Export Feedback Banner */}
        {exportSuccess && (
          <div className="p-3 bg-[#EEF8F1] border border-[#C5E8D2] rounded-xl text-xs text-[#1F6E43] flex items-center gap-2 animate-in fade-in">
            <Check className="w-4 h-4 shrink-0 text-[#1F6E43]" />
            <span className="leading-snug">{exportSuccess}</span>
          </div>
        )}

        {/* Action Button */}
        <button
          type="button"
          onClick={handleExportZip}
          disabled={isExporting || notes.length === 0}
          className="w-full py-3 px-4 bg-[#1E1D1B] hover:bg-[#33312E] active:scale-[0.99] text-white font-medium text-sm rounded-xl flex items-center justify-center gap-2 shadow-sm transition-all disabled:opacity-50 disabled:cursor-not-allowed"
        >
          {isExporting ? (
            <>
              <div className="w-4 h-4 border-2 border-white/30 border-t-white rounded-full animate-spin" />
              <span>Generating ZIP Archive...</span>
            </>
          ) : (
            <>
              <Download className="w-4 h-4" />
              <span>Export Notes ({exportStructure.totalFiles} files in {exportStructure.folders.length} folders)</span>
            </>
          )}
        </button>

        <div className="flex items-center justify-between text-[11px] text-[#A39F98] pt-1 border-t border-[#F2EFE9]">
          <span>Destination Archive:</span>
          <span className="font-mono text-[#75716B]">{dateFolderStr}.zip</span>
        </div>
      </section>

      {/* Directory Hierarchy Preview */}
      <section className="bg-white rounded-2xl border border-[#EFECE6] p-5 shadow-xs space-y-3">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <FolderTree className="w-4 h-4 text-[#F09F33]" />
            <h2 className="text-sm font-semibold text-[#1E1D1B]">Export Directory Structure</h2>
          </div>
          <span className="text-[11px] text-[#A39F98]">
            {exportStructure.folders.length} folder{exportStructure.folders.length > 1 ? 's' : ''}
          </span>
        </div>

        <div className="bg-[#FAF8F5] border border-[#EFECE6] rounded-xl p-3 font-mono text-xs text-[#4A4742] space-y-2 max-h-64 overflow-y-auto">
          {/* Root Directory */}
          <div className="flex items-center gap-1.5 text-[#1E1D1B] font-semibold">
            <Archive className="w-3.5 h-3.5 text-[#F09F33]" />
            <span>{dateFolderStr}/</span>
          </div>

          {/* Subfolders */}
          <div className="pl-4 space-y-2 border-l border-[#E5E0D8] ml-1.5">
            {exportStructure.folders.map(folder => {
              const isExpanded = Boolean(expandedFolders[folder.folderName]);
              const isUntagged = folder.folderName === 'Untagged';

              return (
                <div key={folder.folderName} className="space-y-1">
                  <button
                    type="button"
                    onClick={() => toggleFolder(folder.folderName)}
                    className="flex items-center gap-1.5 w-full text-left hover:text-[#1E1D1B] transition-colors py-0.5 group"
                  >
                    {isExpanded ? (
                      <ChevronDown className="w-3 h-3 text-[#A39F98]" />
                    ) : (
                      <ChevronRight className="w-3 h-3 text-[#A39F98]" />
                    )}
                    <Folder className={`w-3.5 h-3.5 ${isUntagged ? 'text-[#8A867F]' : 'text-[#D9822B]'}`} />
                    <span className="font-medium text-[#1E1D1B]">{folder.folderName}/</span>
                    <span className="text-[10px] ml-auto text-[#A39F98] bg-[#EFECE6] px-1.5 py-0.2 rounded-full">
                      {folder.files.length} {folder.files.length === 1 ? 'file' : 'files'}
                    </span>
                  </button>

                  {/* Nested files */}
                  {isExpanded && (
                    <div className="pl-5 space-y-1 border-l border-[#E5E0D8] ml-1.5 text-[11px] text-[#75716B]">
                      {folder.files.map((file, idx) => (
                        <div
                          key={idx}
                          onClick={() => setPreviewNoteId(file.note.id)}
                          className={`flex items-center gap-1.5 py-0.5 cursor-pointer hover:text-[#1E1D1B] transition-colors ${
                            selectedPreviewNote?.id === file.note.id ? 'text-[#D9822B] font-medium' : ''
                          }`}
                        >
                          <FileText className="w-3 h-3 shrink-0" />
                          <span className="truncate">{file.fileName}</span>
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        </div>

        <p className="text-[11px] text-[#75716B] leading-relaxed">
          • Untagged notes are placed in the <code className="bg-[#FAF8F5] px-1 py-0.5 rounded text-[#1E1D1B]">Untagged/</code> folder.
          <br />
          • If a note contains multiple tags, it will be placed in each corresponding tag folder.
        </p>
      </section>

      {/* Live File Content Preview */}
      {selectedPreviewNote && (
        <section className="bg-white rounded-2xl border border-[#EFECE6] p-5 shadow-xs space-y-3">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2">
              <Sparkles className="w-4 h-4 text-[#F09F33]" />
              <h2 className="text-sm font-semibold text-[#1E1D1B]">Single Note Preview</h2>
            </div>

            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={handleCopyPreview}
                className="text-xs text-[#75716B] hover:text-[#1E1D1B] flex items-center gap-1 px-2.5 py-1 rounded-lg border border-[#EFECE6] hover:bg-[#FAF8F5] transition-colors"
                title="Copy formatted text"
              >
                {copySuccess ? <Check className="w-3.5 h-3.5 text-emerald-600" /> : <Copy className="w-3.5 h-3.5" />}
                <span>{copySuccess ? 'Copied' : 'Copy'}</span>
              </button>

              <button
                type="button"
                onClick={handleDownloadSingleNote}
                className="text-xs text-[#75716B] hover:text-[#1E1D1B] flex items-center gap-1 px-2.5 py-1 rounded-lg border border-[#EFECE6] hover:bg-[#FAF8F5] transition-colors"
                title="Download this note file"
              >
                {singleDownloadSuccess ? (
                  <Check className="w-3.5 h-3.5 text-emerald-600" />
                ) : (
                  <Download className="w-3.5 h-3.5" />
                )}
                <span>Download</span>
              </button>
            </div>
          </div>

          {/* Note Selector Dropdown */}
          <div className="flex items-center gap-2">
            <span className="text-xs text-[#75716B] shrink-0">Preview Note:</span>
            <select
              value={selectedPreviewNote.id}
              onChange={e => setPreviewNoteId(Number(e.target.value))}
              className="text-xs bg-[#FAF8F5] border border-[#EFECE6] rounded-lg px-2.5 py-1.5 text-[#1E1D1B] outline-none w-full truncate cursor-pointer"
            >
              {notes.map(n => (
                <option key={n.id} value={n.id}>
                  {n.title.trim() || n.content.trim().slice(0, 20) || `Fragment #${n.id}`}
                </option>
              ))}
            </select>
          </div>

          {/* Formatted File Content Display */}
          <div className="space-y-1.5">
            <div className="flex items-center justify-between text-[11px] text-[#A39F98] font-mono px-1">
              <span>File: {previewFileName}</span>
              <span>Encoding: UTF-8</span>
            </div>
            <pre className="p-4 bg-[#FAF8F5] border border-[#EFECE6] rounded-xl font-mono text-xs text-[#1E1D1B] whitespace-pre-wrap break-words leading-relaxed max-h-56 overflow-y-auto selection:bg-[#EAE6DF]">
              {previewNoteContent}
            </pre>
          </div>
        </section>
      )}

      {/* Export Rules Specification Reference */}
      <section className="bg-[#FAF8F5] rounded-2xl border border-[#EFECE6] p-4 text-xs space-y-2 text-[#75716B]">
        <div className="flex items-center gap-1.5 text-[#1E1D1B] font-semibold">
          <Info className="w-3.5 h-3.5 text-[#F09F33]" />
          <span>Export Specifications</span>
        </div>
        <ul className="space-y-1 list-disc list-inside leading-relaxed text-[11px] text-[#75716B]">
          <li>
            <strong>Root folder:</strong> <code className="text-[#1E1D1B] font-mono">Fragments_Export_[YYYYMMDD]</code>
          </li>
          <li>
            <strong>Folder classification:</strong> Subfolders organized by tag names. Untagged notes are saved to <code className="text-[#1E1D1B] font-mono">Untagged/</code>.
          </li>
          <li>
            <strong>Multi-tag notes:</strong> Stored in each tagged folder simultaneously.
          </li>
          <li>
            <strong>File naming:</strong> Uses note title (filtered for illegal characters: <code className="text-[#1E1D1B] font-mono">\ / : * ? " &lt; &gt; |</code>). Untitled notes use first 15 characters of content.
          </li>
          <li>
            <strong>Encoding:</strong> Universal UTF-8 plain text for maximum compatibility.
          </li>
        </ul>
      </section>
    </div>
  );
};
