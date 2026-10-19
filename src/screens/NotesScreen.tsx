import React, { useState } from 'react';
import { Pin, Plus, Tag as TagIcon, ArrowLeft, ChevronRight, Folder } from 'lucide-react';
import { Note } from '../types';
import { DateUtils } from '../utils/dateUtils';
import { useFragments } from '../context/FragmentsContext';
import { AppIconShowcaseModal } from '../components/AppIconShowcaseModal';

interface NotesScreenProps {
  notes: Note[];
  onNoteClick: (note: Note) => void;
  onTogglePin: (note: Note) => void;
  onDeleteNote: (note: Note) => void;
  onReorderNotes: (notes: Note[]) => void;
  onAddNote: (initialTagIds?: string[]) => void;
}

export const NotesScreen: React.FC<NotesScreenProps> = ({
  notes,
  onNoteClick,
  onTogglePin,
  onAddNote,
  onReorderNotes
}) => {
  const { tags } = useFragments();
  const [viewMode, setViewMode] = useState<'all' | 'tags'>('all');
  const [selectedTagId, setSelectedTagId] = useState<string | 'untagged' | null>(null);
  const [draggedId, setDraggedId] = useState<number | null>(null);
  const [isIconModalOpen, setIsIconModalOpen] = useState(false);

  // Notes segregation for default 'all' view
  const pinnedNotes = notes.filter(n => n.isPinned);
  const otherNotes = notes.filter(n => !n.isPinned);

  // Untagged notes list
  const untaggedNotes = notes.filter(n => !n.tagIds || n.tagIds.length === 0);

  // Selected tag object if in tag detail view
  const selectedTag = selectedTagId && selectedTagId !== 'untagged'
    ? tags.find(t => t.id === selectedTagId)
    : null;

  // Notes filtered for the currently selected tag detail view
  const filteredNotes = selectedTagId === 'untagged'
    ? untaggedNotes
    : selectedTagId
    ? notes.filter(n => n.tagIds && n.tagIds.includes(selectedTagId))
    : [];

  const filteredPinned = filteredNotes.filter(n => n.isPinned);
  const filteredOther = filteredNotes.filter(n => !n.isPinned);

  // Drag and drop handlers for all notes view
  const handleDragStart = (id: number) => {
    setDraggedId(id);
  };

  const handleDragOver = (e: React.DragEvent) => {
    e.preventDefault();
  };

  const handleDrop = (targetId: number, isPinnedTarget: boolean) => {
    if (draggedId === null || draggedId === targetId) return;

    const list = isPinnedTarget ? [...pinnedNotes] : [...otherNotes];
    const fromIndex = list.findIndex(n => n.id === draggedId);
    const toIndex = list.findIndex(n => n.id === targetId);

    if (fromIndex !== -1 && toIndex !== -1) {
      const [moved] = list.splice(fromIndex, 1);
      list.splice(toIndex, 0, moved);

      const updated = isPinnedTarget ? [...list, ...otherNotes] : [...pinnedNotes, ...list];
      onReorderNotes(updated);
    }
    setDraggedId(null);
  };

  // Toggle between All Notes view and Tag Category view
  const handleToggleTagView = () => {
    if (viewMode === 'tags') {
      setViewMode('all');
      setSelectedTagId(null);
    } else {
      setViewMode('tags');
      setSelectedTagId(null);
    }
  };

  // Back from tag detail to tag category list
  const handleBackToTags = () => {
    setSelectedTagId(null);
  };

  return (
    <div className="w-full max-w-lg mx-auto px-5 pt-7 pb-28">
      {/* Header */}
      <div className="flex items-start justify-between mb-6">
        <div>
          {viewMode === 'tags' && selectedTagId ? (
            /* Tag Detail Header */
            <div className="animate-in fade-in duration-200">
              <button
                type="button"
                onClick={handleBackToTags}
                data-testid="tag_detail_back_button"
                className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#75716B] hover:text-[#1E1D1B] py-1 px-2.5 -ml-2 rounded-lg hover:bg-black/5 active:scale-95 transition-all mb-1.5 cursor-pointer"
              >
                <ArrowLeft className="w-3.5 h-3.5" />
                <span>Back to tags</span>
              </button>

              <h1
                data-testid="notes_page_title"
                className="text-[34px] font-bold text-[#1E1D1B] tracking-tight leading-none flex items-baseline gap-1"
              >
                {selectedTagId === 'untagged' ? (
                  <span>Untagged</span>
                ) : (
                  <>
                    <span className="text-[#F09F33]">#</span>
                    <span>{selectedTag?.name || 'Tag'}</span>
                  </>
                )}
              </h1>

              <p
                data-testid="notes_subtitle"
                className="text-sm font-normal text-[#75716B] mt-1.5"
              >
                {filteredNotes.length === 0
                  ? 'No fragments in this tag'
                  : `${filteredNotes.length} ${filteredNotes.length === 1 ? 'fragment' : 'fragments'}`}
              </p>
            </div>
          ) : (
            /* Main Header (All Notes or Tag Category List) */
            <div>
              <h1
                data-testid="notes_page_title"
                className="text-[34px] font-bold text-[#1E1D1B] tracking-tight leading-none"
              >
                Notes
              </h1>

              <p
                data-testid="notes_subtitle"
                className="text-sm font-normal text-[#75716B] mt-1.5 transition-all duration-200"
              >
                {viewMode === 'tags'
                  ? `${tags.length} ${tags.length === 1 ? 'tag' : 'tags'}`
                  : notes.length === 0
                  ? 'Quiet personal space'
                  : `${notes.length} ${notes.length === 1 ? 'fragment' : 'fragments'}`}
              </p>
            </div>
          )}
        </div>

        {/* Action Buttons: App Icon + Tag Toggle + Add Note */}
        <div className="flex items-center gap-2 shrink-0 pt-0.5">
          {/* App Icon preview & inspector button */}
          <button
            type="button"
            onClick={() => setIsIconModalOpen(true)}
            data-testid="app_icon_button"
            className="w-10 h-10 rounded-full flex items-center justify-center p-1 bg-white border border-[#EAE7E1] hover:border-[#D4CFC6] shadow-2xs hover:scale-105 active:scale-95 transition-all cursor-pointer group"
            title="查看与导出重构 App 图标"
            aria-label="查看与导出重构 App 图标"
          >
            <img src="/app-icon.svg" alt="App Icon" className="w-full h-full object-contain rounded-lg" />
          </button>

          {/* Tag view toggle button */}
          <button
            type="button"
            onClick={handleToggleTagView}
            data-testid="toggle_tag_view_button"
            className={`w-10 h-10 rounded-full flex items-center justify-center transition-all duration-200 active:scale-95 cursor-pointer ${
              viewMode === 'tags'
                ? 'bg-[#FDF4E7] text-[#F09F33] border-1.5 border-[#F09F33] shadow-2xs font-semibold'
                : 'bg-white text-[#75716B] border border-[#EAE7E1] hover:text-[#1E1D1B] hover:border-[#D4CFC6] shadow-2xs'
            }`}
            title={viewMode === 'tags' ? 'Switch to all notes' : 'Browse by tags'}
            aria-label={viewMode === 'tags' ? 'Switch to all notes' : 'Browse by tags'}
          >
            <TagIcon className={`w-4 h-4 transition-transform ${viewMode === 'tags' ? 'fill-current/20 scale-105' : ''}`} />
          </button>

          {/* Add Note Button */}
          <button
            type="button"
            onClick={() => {
              if (viewMode === 'tags' && selectedTagId && selectedTagId !== 'untagged') {
                onAddNote([selectedTagId]);
              } else {
                onAddNote();
              }
            }}
            data-testid="add_note_button"
            className="w-10 h-10 rounded-full bg-[#F09F33] hover:bg-[#C77A1A] text-white flex items-center justify-center shadow-xs active:scale-95 transition-all cursor-pointer"
            title={viewMode === 'tags' && selectedTagId && selectedTagId !== 'untagged' ? `Capture thought in #${selectedTag?.name}` : 'Capture thought'}
            aria-label="Capture thought"
          >
            <Plus className="w-5 h-5" />
          </button>
        </div>
      </div>

      {/* VIEW 1: All Notes Stream (Default View) */}
      {viewMode === 'all' && (
        <div className="animate-in fade-in duration-200">
          {notes.length === 0 ? (
            /* Empty State */
            <div className="py-20 text-center flex flex-col items-center justify-center">
              <p className="text-lg font-medium text-[#1E1D1B]">No fragments yet</p>
              <p className="text-sm text-[#75716B] mt-2 max-w-xs">
                Tap the plus button above or long-press Notes to capture your first thought.
              </p>
            </div>
          ) : (
            <div className="space-y-4">
              {/* Pinned Section */}
              {pinnedNotes.length > 0 && (
                <div className="space-y-2.5">
                  <h2
                    data-testid="section_pinned_header"
                    className="text-xs font-semibold text-[#75716B] tracking-wider uppercase px-1"
                  >
                    Pinned
                  </h2>

                  <div className="space-y-2.5">
                    {pinnedNotes.map(note => (
                      <NoteCard
                        key={note.id}
                        note={note}
                        onClick={() => onNoteClick(note)}
                        onTogglePin={() => onTogglePin(note)}
                        onDragStart={() => handleDragStart(note.id)}
                        onDragOver={handleDragOver}
                        onDrop={() => handleDrop(note.id, true)}
                      />
                    ))}
                  </div>
                </div>
              )}

              {/* Other Notes Section */}
              {otherNotes.length > 0 && (
                <div className="space-y-2.5 pt-1">
                  {pinnedNotes.length > 0 && (
                    <h2
                      data-testid="section_other_notes_header"
                      className="text-xs font-semibold text-[#75716B] tracking-wider uppercase px-1"
                    >
                      Other Notes
                    </h2>
                  )}

                  <div className="space-y-2.5">
                    {otherNotes.map(note => (
                      <NoteCard
                        key={note.id}
                        note={note}
                        onClick={() => onNoteClick(note)}
                        onTogglePin={() => onTogglePin(note)}
                        onDragStart={() => handleDragStart(note.id)}
                        onDragOver={handleDragOver}
                        onDrop={() => handleDrop(note.id, false)}
                      />
                    ))}
                  </div>
                </div>
              )}
            </div>
          )}
        </div>
      )}

      {/* VIEW 2: Tag Category Folder List (Browse by Tag) */}
      {viewMode === 'tags' && selectedTagId === null && (
        <div className="space-y-3 animate-in fade-in duration-200">
          {tags.length === 0 && untaggedNotes.length === 0 ? (
            <div className="py-20 text-center flex flex-col items-center justify-center">
              <div className="w-12 h-12 rounded-2xl bg-[#FDF4E7] text-[#F09F33] flex items-center justify-center mb-3">
                <TagIcon className="w-6 h-6" />
              </div>
              <p className="text-base font-medium text-[#1E1D1B]">No tags yet</p>
              <p className="text-sm text-[#75716B] mt-1.5 max-w-xs">
                Create tags while writing notes to organize them into folders.
              </p>
            </div>
          ) : (
            <div className="space-y-3">
              {/* Tag Cards */}
              {tags.map(tag => {
                const tagNotes = notes.filter(n => n.tagIds && n.tagIds.includes(tag.id));
                const latestNote = tagNotes.length > 0
                  ? tagNotes.reduce((prev, curr) => (curr.updatedAt > prev.updatedAt ? curr : prev), tagNotes[0])
                  : null;

                return (
                  <div
                    key={tag.id}
                    data-testid={`tag_category_card_${tag.name}`}
                    onClick={() => setSelectedTagId(tag.id)}
                    className="p-4 bg-white border border-[#EAE7E1] hover:border-[#D4CFC6] rounded-2xl shadow-xs cursor-pointer transition-all active:scale-[0.99] group text-left relative"
                  >
                    <div className="flex items-center justify-between">
                      <div className="flex items-center gap-3 min-w-0">
                        <div className="w-10 h-10 rounded-xl bg-[#FDF4E7] text-[#F09F33] flex items-center justify-center shrink-0 group-hover:scale-105 transition-transform">
                          <TagIcon className="w-5 h-5 fill-current/20" />
                        </div>
                        <div className="min-w-0">
                          <h3 className="text-base font-semibold text-[#1E1D1B] group-hover:text-[#C77A1A] transition-colors truncate">
                            #{tag.name}
                          </h3>
                          <p className="text-xs text-[#75716B] font-normal mt-0.5">
                            {tagNotes.length} {tagNotes.length === 1 ? 'fragment' : 'fragments'}
                          </p>
                        </div>
                      </div>

                      <ChevronRight className="w-4 h-4 text-[#A39F98] group-hover:text-[#1E1D1B] group-hover:translate-x-0.5 transition-all shrink-0" />
                    </div>

                    {/* Latest note preview snippet and timestamp */}
                    {latestNote ? (
                      <div className="mt-3 pt-2.5 border-t border-[#F5F2ED] flex items-center justify-between gap-3 text-xs">
                        <p className="text-[#75716B] truncate flex-1 min-w-0">
                          {latestNote.title && latestNote.title !== 'Untitled' ? (
                            <span className="font-medium text-[#1E1D1B] mr-1">{latestNote.title}:</span>
                          ) : null}
                          <span>
                            {latestNote.content ? latestNote.content.replace(/\n+/g, ' ') : (latestNote.title || 'Empty fragment')}
                          </span>
                        </p>
                        <span className="text-[11px] text-[#A39F98] shrink-0 font-normal">
                          {DateUtils.formatNoteDate(latestNote.updatedAt)}
                        </span>
                      </div>
                    ) : (
                      <div className="mt-3 pt-2.5 border-t border-[#F5F2ED] text-xs text-[#A39F98] italic">
                        No fragments yet
                      </div>
                    )}
                  </div>
                );
              })}

              {/* Untagged Notes Card (收纳没有添加任何标签的笔记) */}
              {untaggedNotes.length > 0 && (
                <div
                  data-testid="tag_category_card_untagged"
                  onClick={() => setSelectedTagId('untagged')}
                  className="p-4 bg-white border border-[#EAE7E1] hover:border-[#D4CFC6] rounded-2xl shadow-xs cursor-pointer transition-all active:scale-[0.99] group text-left relative"
                >
                  <div className="flex items-center justify-between">
                    <div className="flex items-center gap-3 min-w-0">
                      <div className="w-10 h-10 rounded-xl bg-[#F4F2EC] text-[#75716B] flex items-center justify-center shrink-0 group-hover:scale-105 transition-transform">
                        <Folder className="w-5 h-5 text-[#75716B]" />
                      </div>
                      <div className="min-w-0">
                        <h3 className="text-base font-semibold text-[#1E1D1B] group-hover:text-[#75716B] transition-colors truncate">
                          Untagged
                        </h3>
                        <p className="text-xs text-[#75716B] font-normal mt-0.5">
                          {untaggedNotes.length} {untaggedNotes.length === 1 ? 'fragment' : 'fragments'}
                        </p>
                      </div>
                    </div>

                    <ChevronRight className="w-4 h-4 text-[#A39F98] group-hover:text-[#1E1D1B] group-hover:translate-x-0.5 transition-all shrink-0" />
                  </div>

                  {untaggedNotes.length > 0 && (
                    <div className="mt-3 pt-2.5 border-t border-[#F5F2ED] flex items-center justify-between gap-3 text-xs">
                      <p className="text-[#75716B] truncate flex-1 min-w-0">
                        {untaggedNotes[0].title && untaggedNotes[0].title !== 'Untitled' ? (
                          <span className="font-medium text-[#1E1D1B] mr-1">{untaggedNotes[0].title}:</span>
                        ) : null}
                        <span>
                          {untaggedNotes[0].content ? untaggedNotes[0].content.replace(/\n+/g, ' ') : (untaggedNotes[0].title || 'Empty fragment')}
                        </span>
                      </p>
                      <span className="text-[11px] text-[#A39F98] shrink-0 font-normal">
                        {DateUtils.formatNoteDate(untaggedNotes[0].updatedAt)}
                      </span>
                    </div>
                  )}
                </div>
              )}
            </div>
          )}
        </div>
      )}

      {/* VIEW 3: Tag Detail Page (Dedicated note list for selected tag) */}
      {viewMode === 'tags' && selectedTagId !== null && (
        <div className="animate-in fade-in duration-200">
          {filteredNotes.length === 0 ? (
            <div className="py-20 text-center flex flex-col items-center justify-center">
              <p className="text-base font-medium text-[#1E1D1B]">No fragments in this tag yet</p>
              <p className="text-sm text-[#75716B] mt-1.5 max-w-xs">
                Tap the plus button above to capture a note under this tag.
              </p>
              {selectedTagId !== 'untagged' && (
                <button
                  type="button"
                  onClick={() => onAddNote([selectedTagId])}
                  className="mt-4 px-4 py-2 rounded-full text-xs font-semibold text-white bg-[#F09F33] hover:bg-[#C77A1A] transition-all shadow-xs cursor-pointer active:scale-95"
                >
                  Capture with #{selectedTag?.name}
                </button>
              )}
            </div>
          ) : (
            <div className="space-y-4">
              {/* Pinned section within this tag */}
              {filteredPinned.length > 0 && (
                <div className="space-y-2.5">
                  <h2
                    data-testid="section_pinned_header"
                    className="text-xs font-semibold text-[#75716B] tracking-wider uppercase px-1"
                  >
                    Pinned
                  </h2>

                  <div className="space-y-2.5">
                    {filteredPinned.map(note => (
                      <NoteCard
                        key={note.id}
                        note={note}
                        onClick={() => onNoteClick(note)}
                        onTogglePin={() => onTogglePin(note)}
                        draggable={false}
                      />
                    ))}
                  </div>
                </div>
              )}

              {/* Other notes within this tag */}
              {filteredOther.length > 0 && (
                <div className="space-y-2.5 pt-1">
                  {filteredPinned.length > 0 && (
                    <h2
                      data-testid="section_other_notes_header"
                      className="text-xs font-semibold text-[#75716B] tracking-wider uppercase px-1"
                    >
                      Other Notes
                    </h2>
                  )}

                  <div className="space-y-2.5">
                    {filteredOther.map(note => (
                      <NoteCard
                        key={note.id}
                        note={note}
                        onClick={() => onNoteClick(note)}
                        onTogglePin={() => onTogglePin(note)}
                        draggable={false}
                      />
                    ))}
                  </div>
                </div>
              )}
            </div>
          )}
        </div>
      )}

      {/* App Icon Showcase & Export Modal */}
      <AppIconShowcaseModal
        isOpen={isIconModalOpen}
        onClose={() => setIsIconModalOpen(false)}
      />
    </div>
  );
};

interface NoteCardProps {
  note: Note;
  onClick: () => void;
  onTogglePin: () => void;
  onDragStart?: () => void;
  onDragOver?: (e: React.DragEvent) => void;
  onDrop?: () => void;
  draggable?: boolean;
}

const NoteCard: React.FC<NoteCardProps> = ({
  note,
  onClick,
  onTogglePin,
  onDragStart,
  onDragOver,
  onDrop,
  draggable = true
}) => {
  const { tags } = useFragments();
  const hasTitle = note.title.trim().length > 0 && note.title !== 'Untitled';
  const noteTags = (note.tagIds || [])
    .map(id => tags.find(t => t.id === id))
    .filter((t): t is NonNullable<typeof t> => Boolean(t));

  return (
    <div
      draggable={draggable}
      onDragStart={onDragStart}
      onDragOver={onDragOver}
      onDrop={onDrop}
      data-testid={`note_card_${note.id}`}
      onClick={onClick}
      className="p-4 bg-white border border-[#EAE7E1] hover:border-[#D4CFC6] rounded-2xl shadow-xs cursor-pointer transition-all active:scale-[0.99] group text-left relative"
    >
      <div className="flex items-start justify-between gap-3">
        <div className="flex-1 min-w-0">
          {hasTitle ? (
            <>
              <h3
                data-testid={`note_title_${note.id}`}
                className="text-base font-semibold text-[#1E1D1B] truncate"
              >
                {note.title}
              </h3>
              {note.content.trim() && (
                <p
                  data-testid={`note_content_${note.id}`}
                  className="text-sm leading-relaxed text-[#75716B] line-clamp-3 mt-1.5"
                >
                  {note.content}
                </p>
              )}
            </>
          ) : note.content.trim() ? (
            <p
              data-testid={`note_content_${note.id}`}
              className="text-sm leading-relaxed text-[#1E1D1B] line-clamp-3"
            >
              {note.content}
            </p>
          ) : (
            <span
              data-testid={`note_empty_placeholder_${note.id}`}
              className="text-sm text-[#A39F98] italic"
            >
              Empty Note
            </span>
          )}
        </div>

        <button
          type="button"
          onClick={e => {
            e.stopPropagation();
            onTogglePin();
          }}
          data-testid={`pin_note_${note.id}`}
          className={`p-1.5 rounded-full transition-all shrink-0 ${
            note.isPinned
              ? 'text-[#F09F33]'
              : 'text-[#A39F98] hover:text-[#1E1D1B] opacity-60 group-hover:opacity-100'
          }`}
          title={note.isPinned ? 'Unpin' : 'Pin'}
        >
          <Pin className={`w-4 h-4 ${note.isPinned ? 'fill-current' : ''}`} />
        </button>
      </div>

      {/* Note Tags */}
      {noteTags.length > 0 && (
        <div className="flex flex-wrap items-center gap-1.5 mt-2.5">
          {noteTags.map(tag => (
            <span
              key={tag.id}
              className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md text-[11px] font-medium bg-[#F7F6F2] text-[#75716B] border border-[#EAE7E1]"
            >
              <TagIcon className="w-2.5 h-2.5 text-[#F09F33]" />
              <span>{tag.name}</span>
            </span>
          ))}
        </div>
      )}

      <div className="mt-3 text-xs text-[#A39F98]">
        {DateUtils.formatNoteDate(note.updatedAt)}
      </div>
    </div>
  );
};
