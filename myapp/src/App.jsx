import { useState } from 'react'
import heroImg from './assets/hero.png'
import reactLogo from './assets/react.svg'
import viteLogo from './assets/vite.svg'
import './App.css'

function App() {
  const [count, setCount] = useState(0)

  const initfiles = [
      {num: 1, name: 'kimbo', age: 122},
      {num: 2, name: 'biki', age:1444}
  ]
  const [files, setFiles] = useState(initfiles)
  const addFile = () => {
      const newFile = {num: 3, name: 'thisman', age:69745882}
      setFiles([...files, newFile])
      console.log(files)
  }
    return (
    <>
      <div className="ticks"></div>

     <table>
       <tr>
         <th>sibal</th>
         <th>sibal</th>
         <th>sibal</th>
         <th>sibal</th>
       </tr>
       <tr>
         <th>sibal</th>
         <th>sibal</th>
         <th>sibal</th>
       </tr>
     </table>
      <h1>
        ha ha ha
          <button onClick={addFile} color={"red"}>
              저를 클릭하지마세요
          </button>
      </h1>

      <div className="ticks"></div>
      <section id="spacer"></section>
    </>
  )
}

export default App
