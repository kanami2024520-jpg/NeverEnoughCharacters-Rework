-- GTNH-specific rule: split a voltage prefix such as mvnyc into mv + nyc.
local voltages = {
  "ulv", "lv", "mv", "hv", "ev", "iv", "luv", "zpm",
  "uv", "uhv", "uev", "uiv", "umv", "uxv", "max"
}

function name()
  return "gtnh"
end

function text_handler(s)
  return s
end

function input_handler(s)
  for _, v in ipairs(voltages) do
    if string.sub(s, 1, #v) == v and #s > #v then
      local rest = string.sub(s, #v + 1)
      if string.match(rest, "^%w+") then
        return { v, rest }
      end
    end
  end
  return nil
end
