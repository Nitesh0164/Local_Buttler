// Renders the small markdown subset used in chat replies: headings, bullets and bold.
// Output is plain React text, so nothing in a reply can inject HTML.

function Inline({ text }) {
  return text.split(/(\*\*[^*]+\*\*)/g).map((part, i) =>
    part.startsWith('**') && part.endsWith('**') && part.length > 4
      ? <strong key={i} className="font-semibold">{part.slice(2, -2)}</strong>
      : part
  )
}

export default function FormattedText({ text }) {
  const blocks = []
  text.split('\n').forEach((raw) => {
    const line = raw.trim()
    if (!line) return
    const bullet = line.match(/^[-*•]\s+(.*)/)
    const heading = line.match(/^#{1,6}\s+(.*)/)
    if (bullet) {
      const last = blocks[blocks.length - 1]
      if (last?.type === 'list') last.items.push(bullet[1])
      else blocks.push({ type: 'list', items: [bullet[1]] })
    } else {
      blocks.push(heading ? { type: 'heading', text: heading[1] } : { type: 'text', text: line })
    }
  })

  return (
    <div className="space-y-2 break-words">
      {blocks.map((block, i) => {
        if (block.type === 'heading') return <p key={i} className="font-bold text-base"><Inline text={block.text} /></p>
        if (block.type === 'text') return <p key={i}><Inline text={block.text} /></p>
        return (
          <ul key={i} className="list-disc pl-5 space-y-1">
            {block.items.map((item, j) => <li key={j}><Inline text={item} /></li>)}
          </ul>
        )
      })}
    </div>
  )
}
