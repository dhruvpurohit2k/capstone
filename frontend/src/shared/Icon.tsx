export default function Icon({ name }: { name: string }) {
  return <span className="icon" aria-hidden="true" data-icon={name} />
}
