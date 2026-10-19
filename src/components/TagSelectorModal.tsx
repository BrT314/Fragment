import React, { useState, useEffect } from 'react';
import { Tag as TagIcon, Check, Plus, X } from 'lucide-react';
import { Tag } from '../types';

interface TagSelectorModalProps {
  isOpen: boolean;
  availableTags: Tag[];
  initialSelectedTagIds: string[];
  onConfirm: (selectedTagIds: string[]) => void;
  onDismiss: () => void;
  onCreateTag: (name: string) => Tag;
  onDeleteTag: (tagId: string) => void;
}

export const TagSelectorModal: React.FC<TagSelectorModalProps> = ({
  isOpen,
  availableTags,
  initialSelectedTagIds,
  onConfirm,
  onDismiss,
  onCreateTag,
  onDeleteTag
}) => {
  const [draftSelectedIds, setDraftSelectedIds] = useState<string[]>(initialSelectedTagIds);
  const [newTagName, setNewTagName] = useState('');
  const [duplicateHint, setDuplicateHint] = useState<string | null>(null);

  useEffect(() => {
    if (isOpen) {
      setDraftSelectedIds(initialSelectedTagIds);
      setNewTagName('');
      setDuplicateHint(null);
    }
  }, [isOpen, initialSelectedTagIds]);

  if (!isOpen) return null;

  const handleToggleTag = (tagId: string) => {
    setDraftSelectedIds(prev =>
      prev.includes(tagId) ? prev.filter(id => id !== tagId) : [...prev, tagId]
    );
  };

  const handleDeleteTag = (e: React.MouseEvent, tagId: string) => {
    e.stopPropagation();
    onDeleteTag(tagId);
    setDraftSelectedIds(prev => prev.filter(id => id !== tagId));
  };

  const handleCreateOrSelectTag = (e?: React.FormEvent) => {
    if (e) e.preventDefault();
    const trimmed = newTagName.trim();
    if (!trimmed) return;

    // Case-insensitive deduplication check
    const existing = availableTags.find(
      t => t.name.trim().toLowerCase() === trimmed.toLowerCase()
    );

    if (existing) {
      // If tag exists, reuse it and select it
      if (!draftSelectedIds.includes(existing.id)) {
        setDraftSelectedIds(prev => [...prev, existing.id]);
      }
      setDuplicateHint(`Existing tag "${existing.name}" selected`);
      setTimeout(() => setDuplicateHint(null), 2500);
      setNewTagName('');
    } else {
      // Create new tag, add to global list and select it
      const createdTag = onCreateTag(trimmed);
      setDraftSelectedIds(prev => (prev.includes(createdTag.id) ? prev : [...prev, createdTag.id]));
      setNewTagName('');
      setDuplicateHint(null);
    }
  };

  const handleConfirm = () => {
    onConfirm(draftSelectedIds);
    onDismiss();
  };

  const subtitleText =
    draftSelectedIds.length === 1
      ? '1 tag selected'
      : draftSelectedIds.length > 1
      ? `${draftSelectedIds.length} tags selected`
      : 'Categorize your notes';

  return (
    <div
      className="fixed inset-0 z-60 bg-black/40 backdrop-blur-xs flex items-center justify-center p-4 animate-in fade-in duration-150"
      onClick={e => {
        if (e.target === e.currentTarget) onDismiss();
      }}
      data-testid="tag_selector_backdrop"
    >
      <div
        className="w-full max-w-sm bg-[#FAF8F5] rounded-3xl shadow-2xl border border-[#EAE7E1] overflow-hidden flex flex-col animate-in zoom-in-95 duration-150"
        role="dialog"
        aria-modal="true"
        aria-labelledby="tag_modal_title"
        data-testid="tag_selector_modal"
      >
        {/* Header */}
        <div className="flex items-center justify-between px-5 pt-5 pb-3">
          <div className="flex items-center gap-2.5">
            <div className="w-8 h-8 rounded-full bg-[#FDF4E7] text-[#F09F33] flex items-center justify-center">
              <TagIcon className="w-4 h-4" />
            </div>
            <div>
              <h2
                id="tag_modal_title"
                className="text-base font-bold text-[#1E1D1B] tracking-tight"
                data-testid="tag_modal_title"
              >
                Tags
              </h2>
              <p className="text-xs text-[#75716B]">
                {subtitleText}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onDismiss}
            data-testid="tag_modal_close_button"
            className="w-8 h-8 rounded-full flex items-center justify-center text-[#75716B] hover:text-[#1E1D1B] hover:bg-black/5 active:scale-95 transition-all"
            aria-label="Close"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {/* Tag input section */}
        <div className="px-5 py-2">
          <form onSubmit={handleCreateOrSelectTag} className="flex items-center gap-2">
            <div className="flex-1 relative">
              <input
                type="text"
                value={newTagName}
                onChange={e => {
                  setNewTagName(e.target.value);
                  if (duplicateHint) setDuplicateHint(null);
                }}
                placeholder="New tag name..."
                data-testid="new_tag_input"
                className="w-full bg-white border border-[#E5E0D8] rounded-xl px-3.5 py-2 text-sm text-[#1E1D1B] placeholder-[#A39F98] focus:outline-none focus:border-[#F09F33] focus:ring-1 focus:ring-[#F09F33] transition-all"
                maxLength={30}
              />
            </div>
            <button
              type="submit"
              disabled={!newTagName.trim()}
              data-testid="add_tag_button"
              className="px-3.5 py-2 rounded-xl text-sm font-medium bg-[#F09F33] text-white hover:bg-[#C77A1A] disabled:opacity-40 disabled:hover:bg-[#F09F33] active:scale-95 transition-all flex items-center gap-1 shrink-0 shadow-xs cursor-pointer disabled:cursor-not-allowed"
            >
              <Plus className="w-4 h-4" />
              <span>Add</span>
            </button>
          </form>

          {duplicateHint && (
            <p className="text-xs text-[#C77A1A] mt-1.5 px-1 animate-in fade-in duration-150">
              {duplicateHint}
            </p>
          )}
        </div>

        {/* Tag chips list */}
        <div className="px-5 py-3 max-h-60 overflow-y-auto">
          {availableTags.length === 0 ? (
            <div className="py-8 text-center text-xs text-[#A39F98] leading-relaxed">
              No tags yet. Enter a name above to create your first tag.
            </div>
          ) : (
            <div className="flex flex-wrap gap-2 py-1">
              {availableTags.map(tag => {
                const isSelected = draftSelectedIds.includes(tag.id);
                return (
                  <div
                    key={tag.id}
                    data-testid={`tag_chip_${tag.id}`}
                    className={`inline-flex items-center gap-1.5 pl-3 pr-1.5 py-1.5 rounded-full text-xs font-medium transition-all select-none group ${
                      isSelected
                        ? 'bg-[#FDF4E7] text-[#C77A1A] border-1.5 border-[#F09F33] shadow-2xs font-semibold'
                        : 'bg-white text-[#75716B] border border-[#E5E0D8] hover:border-[#D4CFC6] hover:bg-[#F5F3EF]'
                    }`}
                  >
                    <button
                      type="button"
                      onClick={() => handleToggleTag(tag.id)}
                      className="inline-flex items-center gap-1.5 cursor-pointer outline-none"
                    >
                      {isSelected && <Check className="w-3.5 h-3.5 text-[#F09F33]" />}
                      <span>{tag.name}</span>
                    </button>
                    {/* Delete Tag Button */}
                    <button
                      type="button"
                      onClick={e => handleDeleteTag(e, tag.id)}
                      data-testid={`delete_tag_${tag.id}`}
                      className="w-4 h-4 rounded-full flex items-center justify-center text-[#A39F98] hover:text-red-600 hover:bg-black/5 active:scale-90 transition-all cursor-pointer ml-0.5"
                      aria-label={`Delete tag "${tag.name}"`}
                      title={`Delete "${tag.name}"`}
                    >
                      <X className="w-3 h-3" />
                    </button>
                  </div>
                );
              })}
            </div>
          )}
        </div>

        {/* Modal footer with Cancel and Done actions */}
        <div className="flex items-center justify-end gap-2.5 px-5 py-4 bg-[#F5F2ED]/70 border-t border-[#EAE7E1] mt-2">
          <button
            type="button"
            onClick={onDismiss}
            data-testid="tag_modal_cancel_button"
            className="px-4 py-2 text-sm font-medium text-[#75716B] hover:text-[#1E1D1B] hover:bg-black/5 rounded-full transition-all active:scale-95 cursor-pointer"
          >
            Cancel
          </button>
          <button
            type="button"
            onClick={handleConfirm}
            data-testid="tag_modal_confirm_button"
            className="px-5 py-2 text-sm font-semibold text-white bg-[#F09F33] hover:bg-[#C77A1A] rounded-full transition-all active:scale-95 shadow-xs cursor-pointer"
          >
            Done
          </button>
        </div>
      </div>
    </div>
  );
};
