import JSZip from 'jszip';
import { Note, Tag } from '../types';

export interface ExportOptions {
  format: 'txt' | 'md';
  headerLanguage: 'zh' | 'en';
}

/**
 * Filter out illegal characters for Windows, Linux, and macOS file systems:
 * \ / : * ? " < > | as well as control chars and newlines.
 * If note title is absent, truncate the first 15 characters of content.
 */
export function sanitizeFileName(
  title?: string,
  content?: string,
  fallbackId?: number
): string {
  let baseName = '';
  const trimmedTitle = title ? title.trim() : '';

  if (trimmedTitle.length > 0) {
    baseName = trimmedTitle;
  } else if (content && content.trim().length > 0) {
    // Truncate first 15 characters of note content
    baseName = content.trim().slice(0, 15).trim();
  } else {
    baseName = fallbackId ? `Fragment_${fallbackId}` : 'Untitled';
  }

  // Remove illegal file system characters: \ / : * ? " < > |
  baseName = baseName.replace(/[\\/:*?"<>|\r\n\t]/g, '_');
  // Strip trailing dots and spaces (forbidden by Windows)
  baseName = baseName.replace(/[. ]+$/, '').trim();

  if (!baseName) {
    baseName = fallbackId ? `Fragment_${fallbackId}` : 'Untitled';
  }

  return baseName;
}

/**
 * Format timestamp to YYYY-MM-DD HH:mm (24-hour time)
 */
export function formatNoteDate(timestamp: number): string {
  const d = new Date(timestamp);
  const pad = (n: number) => n.toString().padStart(2, '0');
  const year = d.getFullYear();
  const month = pad(d.getMonth() + 1);
  const day = pad(d.getDate());
  const hours = pad(d.getHours());
  const minutes = pad(d.getMinutes());
  return `${year}-${month}-${day} ${hours}:${minutes}`;
}

/**
 * Format export timestamp for root folder: YYYYMMDD
 */
export function formatExportDate(d: Date = new Date()): string {
  const pad = (n: number) => n.toString().padStart(2, '0');
  const year = d.getFullYear();
  const month = pad(d.getMonth() + 1);
  const day = pad(d.getDate());
  return `${year}${month}${day}`;
}

/**
 * Build single note file content according to requirement specifications.
 * Format for plain text (.txt):
 * [标题] What is Fragments (or [Title])
 * [时间] 2023-10-18 15:43 (or [Date])
 * [标签] #sffv (or [Tags])
 *
 * <Note Content>
 */
export function buildNoteFileContent(
  note: Note,
  allTags: Tag[],
  options: ExportOptions
): string {
  const tagMap = new Map<string, Tag>();
  allTags.forEach(t => tagMap.set(t.id, t));

  const noteTags = (note.tagIds || [])
    .map(id => tagMap.get(id))
    .filter((t): t is Tag => Boolean(t));

  const tagString =
    noteTags.length > 0
      ? noteTags.map(t => `#${t.name}`).join(' ')
      : options.headerLanguage === 'zh'
      ? '#untagged'
      : '#untagged';

  const noteTitle = note.title.trim() || (options.headerLanguage === 'zh' ? '无标题' : 'Untitled');
  const formattedDate = formatNoteDate(note.updatedAt || Date.now());
  const noteContent = note.content || '';

  if (options.format === 'md') {
    if (options.headerLanguage === 'zh') {
      return `[标题] ${noteTitle}\n[时间] ${formattedDate}\n[标签] ${tagString}\n\n${noteContent}`;
    }
    return `[Title] ${noteTitle}\n[Date] ${formattedDate}\n[Tags] ${tagString}\n\n${noteContent}`;
  }

  // Plain Text (.txt) format
  if (options.headerLanguage === 'zh') {
    return `[标题] ${noteTitle}\n[时间] ${formattedDate}\n[标签] ${tagString}\n\n${noteContent}`;
  }

  return `[Title] ${noteTitle}\n[Date] ${formattedDate}\n[Tags] ${tagString}\n\n${noteContent}`;
}

export interface ExportStructureItem {
  folderName: string;
  files: {
    fileName: string;
    note: Note;
    content: string;
  }[];
}

/**
 * Prepares the organized tree structure of files and folders before packaging into ZIP.
 */
export function prepareExportStructure(
  notes: Note[],
  tags: Tag[],
  options: ExportOptions
): { rootFolderName: string; folders: ExportStructureItem[]; totalFiles: number } {
  const rootFolderName = `Fragments_Export_${formatExportDate()}`;
  const tagMap = new Map<string, Tag>();
  tags.forEach(t => tagMap.set(t.id, t));

  const ext = options.format === 'md' ? '.md' : '.txt';
  const foldersMap = new Map<string, { fileName: string; note: Note; content: string }[]>();

  // Helper to append a file with collision resolution within the same folder
  const addFileToFolder = (folder: string, note: Note) => {
    if (!foldersMap.has(folder)) {
      foldersMap.set(folder, []);
    }
    const currentList = foldersMap.get(folder)!;
    const baseName = sanitizeFileName(note.title, note.content, note.id);
    const content = buildNoteFileContent(note, tags, options);

    let fileName = `${baseName}${ext}`;
    let counter = 1;

    // Avoid duplicate names in same folder
    while (currentList.some(item => item.fileName.toLowerCase() === fileName.toLowerCase())) {
      counter++;
      fileName = `${baseName} (${counter})${ext}`;
    }

    currentList.push({ fileName, note, content });
  };

  notes.forEach(note => {
    const validTagNames: string[] = [];
    if (note.tagIds && note.tagIds.length > 0) {
      note.tagIds.forEach(tId => {
        const tagObj = tagMap.get(tId);
        if (tagObj && tagObj.name.trim()) {
          validTagNames.push(tagObj.name.trim());
        }
      });
    }

    if (validTagNames.length === 0) {
      // Untagged note goes into "Untagged" folder
      addFileToFolder('Untagged', note);
    } else {
      // If note has multiple tags, it is included in all corresponding tag folders
      validTagNames.forEach(tagName => {
        // Sanitize tag name for folder path
        const safeFolderName = tagName.replace(/[\\/:*?"<>|\r\n\t]/g, '_').trim() || 'Untagged';
        addFileToFolder(safeFolderName, note);
      });
    }
  });

  const folders: ExportStructureItem[] = Array.from(foldersMap.entries())
    .map(([folderName, files]) => ({
      folderName,
      files
    }))
    .sort((a, b) => {
      // Keep Untagged at the end for clean navigation
      if (a.folderName === 'Untagged') return 1;
      if (b.folderName === 'Untagged') return -1;
      return a.folderName.localeCompare(b.folderName);
    });

  const totalFiles = folders.reduce((sum, f) => sum + f.files.length, 0);

  return { rootFolderName, folders, totalFiles };
}

/**
 * Builds the ZIP archive in memory using JSZip and returns a Blob.
 */
export async function buildExportZip(
  notes: Note[],
  tags: Tag[],
  options: ExportOptions
): Promise<{ blob: Blob; rootFolderName: string; totalFiles: number }> {
  const { rootFolderName, folders, totalFiles } = prepareExportStructure(notes, tags, options);
  const zip = new JSZip();
  const root = zip.folder(rootFolderName);

  if (!root) {
    throw new Error('Failed to create root export folder in archive');
  }

  folders.forEach(folderItem => {
    const folder = root.folder(folderItem.folderName);
    if (folder) {
      folderItem.files.forEach(fileItem => {
        // UTF-8 plain text / markdown
        folder.file(fileItem.fileName, fileItem.content);
      });
    }
  });

  const blob = await zip.generateAsync({
    type: 'blob',
    mimeType: 'application/zip',
    compression: 'DEFLATE',
    compressionOptions: { level: 6 }
  });

  return { blob, rootFolderName, totalFiles };
}

/**
 * Trigger direct browser download for Blob
 */
export function downloadBlob(blob: Blob, fileName: string) {
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = fileName;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
