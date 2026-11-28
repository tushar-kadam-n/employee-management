import axios from 'axios'
export function getErrorMessage(error:unknown,fallback:string):string{
  if(axios.isAxiosError<{message?:string}>(error))return error.response?.data?.message||error.message||fallback
  return fallback
}
