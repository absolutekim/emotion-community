import type { CommunityPostCommentResponse } from './api/community.ts'

export type CommentTreeNode = CommunityPostCommentResponse & { children: CommentTreeNode[] }

export function buildCommentTree(comments: CommunityPostCommentResponse[]): CommentTreeNode[] {
  const nodes = new Map<number, CommentTreeNode>()
  for (const comment of comments) {
    nodes.set(comment.id, { ...comment, children: [] })
  }

  const roots: CommentTreeNode[] = []
  for (const comment of comments) {
    const node = nodes.get(comment.id)
    if (!node) continue
    if (comment.parentId == null) {
      roots.push(node)
      continue
    }
    const parent = nodes.get(comment.parentId)
    if (parent) {
      parent.children.push(node)
    } else {
      roots.push(node)
    }
  }

  const sortByCreated = (a: CommentTreeNode, b: CommentTreeNode) =>
    a.createdAt.localeCompare(b.createdAt) || a.id - b.id

  const sortRecursive = (list: CommentTreeNode[]) => {
    list.sort(sortByCreated)
    for (const node of list) {
      sortRecursive(node.children)
    }
  }
  sortRecursive(roots)
  return roots
}