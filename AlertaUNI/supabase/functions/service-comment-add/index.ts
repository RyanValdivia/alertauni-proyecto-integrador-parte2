import { authProfile, readBody, serveFn } from '../_shared/ctx.ts'
import { addComment } from '../_shared/comments.ts'

serveFn(async (req) => addComment(await authProfile(req), await readBody(req), false))
