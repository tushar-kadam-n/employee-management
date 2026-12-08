import { Icon } from "./Icon";

interface SearchInputProps {
  label: string;
  placeholder: string;
  value: string;
  onChange: (value: string) => void;
  className?: string;
}

export function SearchInput({
  label,
  placeholder,
  value,
  onChange,
  className = "",
}: SearchInputProps) {
  return (
    <label className={`search-field ${className}`.trim()}>
      <Icon name="search" />
      <span className="sr-only">{label}</span>
      <input
        type="search"
        aria-label={label}
        placeholder={placeholder}
        value={value}
        onChange={(event) => onChange(event.target.value)}
      />
    </label>
  );
}
