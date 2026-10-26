import React, { useState, useEffect } from 'react';
import { ArrowLeft, Trash2, Pin, Tag as TagIcon } from 'lucide-react';
import { Note } from '../types';
import { DateUtils } from '../utils/dateUtils';
import { useFragments } from '../context/FragmentsContext';
import { TagSelectorModal } from './TagSelectorModal';

interface NoteEditorModalProps {
  isOpen: boolean;
  noteToEdit: Note | null;
  initialTagIds?: string[];
  onDismiss: () => void;
  onSave: (title: string, content: string, isPinned: boolean, tagIds?: string[]) => void;
  onDelete: (note: Note) => void;
}

export const NoteEditorModal: React.FC<NoteEditorModalProps> = ({
  isOpen,
  noteToEdit,
  initialTagIds,
  onDismiss,
  onSave,
  onDelete
}) => {
  const { tags, createTag, deleteTag, autoSaveNote } = useFragments();
  const [title, setTitle] = useState('');
  const [content, setContent] = useState('');
  const [isPinned, setIsPinned] = useState(false);
  const [selectedTagIds, setSelectedTagIds] = useState<string[]>([]);
  const [isTagModalOpen, setIsTagModalOpen] = useState(false);
  const [activeEditingNoteId, setActiveEditingNoteId] = useState<number | null>(noteToEdit?.id || null);

  useEffect(() => {
    if (isOpen) {
      if (noteToEdit?.id !== activeEditingNoteId) {
        setActiveEditingNoteId(noteToEdit?.id || null);
        setTitle(noteToEdit?.title === 'Untitled' ? '' : noteToEdit?.title || '');
        setContent(noteToEdit?.content || '');
        setIsPinned(noteToEdit?.isPinned || false);
        setSelectedTagIds(noteToEdit?.tagIds || initialTagIds || []);
      }
      setIsTagModalOpen(false);
    }
  }, [isOpen, noteToEdit?.id, initialTagIds]);

  // Auto-save every 10 seconds while the editor is open
  useEffect(() => {
    if (!isOpen) return;
    const interval = setInterval(() => {
      const trimmedTitle = title.trim();
      const trimmedContent = content.trim();
      if (trimmedTitle || trimmedContent) {
        autoSaveNote(title, content, isPinned, selectedTagIds);
      }
    }, 10000);
    return () => clearInterval(interval);
  }, [isOpen, title, content, isPinned, selectedTagIds, autoSaveNote]);

  if (!isOpen) return null;

  const handleSave = () => {
    onSave(title, content, isPinned, selectedTagIds);
  };

  const handleDismiss = () => {
    const trimmedTitle = title.trim();
    const trimmedContent = content.trim();
    if (trimmedTitle || trimmedContent) {
      autoSaveNote(title, content, isPinned, selectedTagIds);
    }
    setIsTagModalOpen(false);
    onDismiss();
  };

  const hasTags = selectedTagIds.length > 0;
  const dateText = noteToEdit
    ? DateUtils.formatNoteDate(noteToEdit.updatedAt)
    : 'New thought';

  // Find tags attached to this note for display
  const currentTags = selectedTagIds
    .map(id => tags.find(t => t.id === id))
    .filter((t): t is NonNullable<typeof t> => Boolean(t));

  return (
    <>
      <div className="fixed inset-0 z-50 bg-[#F7F6F2] flex flex-col animate-in fade-in zoom-in-98 duration-200">
        <div className="max-w-2xl w-full mx-auto flex-1 flex flex-col px-5 py-4">
          {/* Top App Bar */}
          <div className="flex items-center justify-between py-2 mb-3">
            <button
              type="button"
              onClick={handleDismiss}
              data-testid="note_back_button"
              className="w-10 h-10 rounded-full flex items-center justify-center text-[#1E1D1B] hover:bg-black/5 active:scale-95 transition-all"
              aria-label="Back"
            >
              <ArrowLeft className="w-5 h-5" />
            </button>

            <div className="flex items-center gap-1.5">
              {/* Trash can delete icon */}
              {noteToEdit && (
                <button
                  type="button"
                  onClick={() => onDelete(noteToEdit)}
                  data-testid="note_delete_button"
                  className="w-10 h-10 rounded-full flex items-center justify-center text-[#75716B] hover:text-red-600 hover:bg-black/5 active:scale-95 transition-all"
                  aria-label="Delete note"
                >
                  <Trash2 className="w-5 h-5" />
                </button>
              )}

              {/* Tag icon button next to trash can */}
              <button
                type="button"
                onClick={() => setIsTagModalOpen(true)}
                data-testid="note_tag_button"
                className={`w-10 h-10 rounded-full flex items-center justify-center transition-all active:scale-95 relative ${
                  hasTags
                    ? 'text-[#F09F33] bg-[#FDF4E7]'
                    : 'text-[#75716B] hover:bg-black/5'
                }`}
                aria-label={hasTags ? `${selectedTagIds.length} tags selected` : 'Add tags'}
                title={hasTags ? `Tags (${selectedTagIds.length})` : 'Add tags'}
              >
                <TagIcon className={`w-5 h-5 ${hasTags ? 'fill-current/20' : ''}`} />
                {hasTags && (
                  <span className="absolute top-1.5 right-1.5 w-2 h-2 rounded-full bg-[#F09F33]" />
                )}
              </button>

              {/* Pin icon button */}
              <button
                type="button"
                onClick={() => setIsPinned(!isPinned)}
                data-testid="note_pin_button"
                className={`w-10 h-10 rounded-full flex items-center justify-center transition-all active:scale-95 ${
                  isPinned
                    ? 'text-[#F09F33] bg-[#FDF4E7]'
                    : 'text-[#75716B] hover:bg-black/5'
                }`}
                aria-label={isPinned ? 'Unpin note' : 'Pin note'}
              >
                <Pin className={`w-5 h-5 ${isPinned ? 'fill-current' : ''}`} />
              </button>

              {/* Save button - position, spacing and interaction intact */}
              <button
                type="button"
                onClick={handleSave}
                data-testid="note_save_button"
                className="ml-2 px-5 py-2 text-sm font-semibold text-white bg-[#F09F33] hover:bg-[#C77A1A] rounded-full active:scale-95 transition-all shadow-xs"
              >
                Save
              </button>
            </div>
          </div>

          {/* Date & Metadata */}
          <div className="flex items-center justify-between text-xs font-medium text-[#A39F98] px-1 py-1 mb-1">
            <span>{dateText}</span>
          </div>

          {/* Tag Chips in Editor */}
          {currentTags.length > 0 && (
            <div className="flex flex-wrap items-center gap-1.5 px-1 pb-2">
              {currentTags.map(tag => (
                <button
                  key={tag.id}
                  type="button"
                  onClick={() => setIsTagModalOpen(true)}
                  data-testid={`note_tag_chip_${tag.id}`}
                  className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-medium bg-[#FDF4E7] text-[#C77A1A] border border-[#F09F33]/30 hover:bg-[#faebd4] active:scale-95 transition-all cursor-pointer"
                  title="Edit tags"
                >
                  <TagIcon className="w-3 h-3 text-[#F09F33]" />
                  <span>{tag.name}</span>
                </button>
              ))}
            </div>
          )}

          {/* Title Input */}
          <input
            type="text"
            value={title}
            onChange={e => setTitle(e.target.value)}
            placeholder="Title"
            data-testid="note_title_input"
            className="w-full text-2xl font-bold text-[#1E1D1B] placeholder-[#A39F98] bg-transparent outline-none py-2 px-1 tracking-tight"
            autoFocus={!noteToEdit}
          />

          {/* Subtle Divider */}
          <div className="h-[1px] bg-[#EFECE6] my-2" />

          {/* Content Textarea */}
          <textarea
            value={content}
            onChange={e => setContent(e.target.value)}
            placeholder="Write your thought..."
            data-testid="note_content_input"
            className="w-full flex-1 text-base leading-relaxed text-[#1E1D1B] placeholder-[#A39F98] bg-transparent outline-none resize-none px-1 py-2 font-normal"
          />
        </div>
      </div>

      {/* Tag Selector Modal */}
      <TagSelectorModal
        isOpen={isTagModalOpen}
        availableTags={tags}
        initialSelectedTagIds={selectedTagIds}
        onConfirm={newTagIds => setSelectedTagIds(newTagIds)}
        onDismiss={() => setIsTagModalOpen(false)}
        onCreateTag={createTag}
        onDeleteTag={deleteTag}
      />
    </>
  );
};
